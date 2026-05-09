package main

import (
    "encoding/json"
    "flag"
    "fmt"
    "log"
    "math/rand"
    "net"
    "strings"
    "sync"
    "time"
)

// Simple in‑memory mock of one or more WiZ bulbs.
// It listens on UDP port 38899 (the official WiZ command port) and
// responds to the subset of commands the Kotlin app uses:
//   • registration (discover – register:false)
//   • getPilot
//   • setPilot
//   • any other method – generic success response.
// Each simulated bulb has a unique MAC address and independent state.

type BulbState struct {
    MAC     string
    State   bool
    Dimming int
    SceneID int
    Temp    int
    R, G, B int
    RSSI    int
    Speed   int
    mu      sync.Mutex
}

type wizRequest struct {
    Method string          `json:"method"`
    ID     *int            `json:"id,omitempty"`
    Params json.RawMessage `json:"params,omitempty"`
}

type wizResponse struct {
    Method string                 `json:"method"`
    Env    string                 `json:"env,omitempty"`
    Result map[string]interface{} `json:"result,omitempty"`
    Error  interface{}            `json:"error,omitempty"`
}

func main() {
    rand.Seed(time.Now().UnixNano())
    // Number of mock bulbs (default 1). Example: go run . -n 3
    bulbCount := flag.Int("n", 1, "number of mock bulbs to simulate")
    flag.Parse()

    // Initialise the requested number of bulbs, each with its own MAC.
    var bulbs []*BulbState
    for i := 0; i < *bulbCount; i++ {
        bulbs = append(bulbs, &BulbState{
            MAC:     randomMAC(),
            State:   false,
            Dimming: 100,
            SceneID: 0,
            Temp:    4000,
            R:       255,
            G:       255,
            B:       255,
            RSSI:    -40,
            Speed:   0,
        })
    }

    // Bind a single UDP socket on the command port – the mock will reply
    // on behalf of each bulb, preserving their distinct MACs.
    addr := net.UDPAddr{Port: 38899, IP: net.ParseIP("0.0.0.0")}
    conn, err := net.ListenUDP("udp", &addr)
    if err != nil {
        log.Fatalf("Failed to bind UDP port 38899: %v", err)
    }
    defer conn.Close()
    log.Printf("Mock WiZ server listening on %s – simulating %d bulb(s)", addr.String(), len(bulbs))

    buf := make([]byte, 2048)
    for {
        n, remote, err := conn.ReadFromUDP(buf)
        if err != nil {
            log.Printf("Read error: %v", err)
            continue
        }
        data := make([]byte, n)
        copy(data, buf[:n])
        // Dispatch the packet to each simulated bulb; each will generate its own response.
        for idx, b := range bulbs {
            go handlePacket(conn, remote, data, b, idx)
        }
    }
}

func handlePacket(conn *net.UDPConn, remote *net.UDPAddr, data []byte, bulb *BulbState, idx int) {
    var req wizRequest
    if err := json.Unmarshal(data, &req); err != nil {
        log.Printf("Invalid JSON from %s: %v", remote.String(), err)
        return
    }

    switch strings.ToLower(req.Method) {
    case "registration":
        // Discovery packet – simply answer with a getPilot‑style payload.
        sendResponse(conn, remote, buildGetPilotResponse(bulb, idx))
    case "getpilot":
        sendResponse(conn, remote, buildGetPilotResponse(bulb, idx))
    case "setpilot":
        // Mutate bulb state according to supplied parameters.
        var params map[string]interface{}
        if len(req.Params) > 0 {
            if err := json.Unmarshal(req.Params, &params); err != nil {
                log.Printf("Failed to parse setPilot params: %v", err)
            } else {
                bulb.mu.Lock()
                if v, ok := params["state"].(bool); ok {
                    bulb.State = v
                }
                if v, ok := params["dimming"].(float64); ok {
                    bulb.Dimming = int(v)
                }
                if v, ok := params["sceneId"].(float64); ok {
                    bulb.SceneID = int(v)
                }
                if v, ok := params["temp"].(float64); ok {
                    bulb.Temp = int(v)
                }
                if r, ok := params["r"].(float64); ok {
                    bulb.R = int(r)
                }
                if g, ok := params["g"].(float64); ok {
                    bulb.G = int(g)
                }
                if b, ok := params["b"].(float64); ok {
                    bulb.B = int(b)
                }
                bulb.mu.Unlock()
            }
        }
        // A generic success response matches what the real bulbs send.
        sendResponse(conn, remote, wizResponse{Method: "setPilot", Env: "pro", Result: map[string]interface{}{ "success": true }})
    default:
        // Unknown/unsupported method – still acknowledge success.
        sendResponse(conn, remote, wizResponse{Method: req.Method, Env: "pro", Result: map[string]interface{}{ "success": true }})
    }
}

func buildGetPilotResponse(bulb *BulbState, index int) wizResponse {
    bulb.mu.Lock()
    defer bulb.mu.Unlock()
    // Simulate a distinct IP per bulb (e.g., 192.168.0.100 + index)
    fakeIP := fmt.Sprintf("192.168.0.%d", 100+index)
    result := map[string]interface{}{
        "mac":     bulb.MAC,
        "rssi":    bulb.RSSI,
        "src":     fakeIP,
        "state":   bulb.State,
        "sceneId": bulb.SceneID,
        "dimming": bulb.Dimming,
        "temp":    bulb.Temp,
        "r":       bulb.R,
        "g":       bulb.G,
        "b":       bulb.B,
        "speed":   bulb.Speed,
    }
    return wizResponse{Method: "getPilot", Env: "pro", Result: result}
}

func sendResponse(conn *net.UDPConn, remote *net.UDPAddr, resp wizResponse) {
    data, err := json.Marshal(resp)
    if err != nil {
        log.Printf("Failed to marshal response: %v", err)
        return
    }
    if _, err := conn.WriteToUDP(data, remote); err != nil {
        log.Printf("Failed to send response to %s: %v", remote.String(), err)
    }
}

func randomMAC() string {
    b := make([]byte, 6)
    rand.Read(b)
    b[0] = (b[0] | 2) & 0xfe // set local bit, clear multicast bit
    parts := make([]string, 6)
    for i, v := range b {
        parts[i] = strings.ToUpper(hexByte(v))
    }
    return strings.Join(parts, ":")
}

func hexByte(b byte) string {
    const hex = "0123456789ABCDEF"
    return string([]byte{hex[b>>4], hex[b&0x0F]})
}
