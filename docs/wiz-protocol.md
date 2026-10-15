# WiZ local UDP protocol — reference

Wire-level reference for the reverse-engineered WiZ LAN protocol. Reach for this when touching
`protocol/`, adding a command parameter, or debugging discovery. The invariants that must hold in
code live in [AGENTS.md](../AGENTS.md) §3.

## Transport

| Property | Value |
|----------|-------|
| Transport | UDP (connectionless datagrams) |
| Command Port | **38899** (send commands TO bulbs) |
| Heartbeat/Listen Port | **38900** (bulbs broadcast status FROM here) |
| Payload | UTF-8 JSON, one object per datagram |
| Authentication | **None** — any device on the LAN can control bulbs |
| Prerequisite | "Allow local communication" must be enabled in the official WiZ app (Settings → Security) |

## Message format

Every message is a JSON object with a `"method"` field and optional `"params"`:

```json
{
  "method": "<methodName>",
  "id": <optional_int>,
  "params": { ... }
}
```

Responses include `"result"` or `"error"`:

```json
{ "method": "setPilot", "env": "pro", "result": { "success": true } }
```

The app validates the response `id` against the request to prevent UDP cross-talk between concurrent commands.

## Methods

### Get methods (query state)

| Method | Description | Example Request |
|--------|------------|-----------------|
| `getPilot` | Get current bulb state | `{"method":"getPilot","params":{}}` |
| `getSystemConfig` | Get hardware config | `{"method":"getSystemConfig","params":{}}` |
| `getDevInfo` | Get device info (MAC, firmware) | `{"method":"getDevInfo","params":{}}` |
| `getUserConfig` | Get user configuration | `{"method":"getUserConfig","params":{}}` |
| `getWifiConfig` | Get WiFi configuration | `{"method":"getWifiConfig","params":{}}` |

**`getPilot` response examples:**

```json
// Color temperature mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-60,"src":"","state":true,"sceneId":0,"temp":5075,"dimming":47}}

// Scene mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-65,"src":"","state":true,"sceneId":12,"speed":100,"temp":4200,"dimming":47}}

// Rhythm mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-63,"src":"","state":true,"sceneId":14,"speed":100,"dimming":100,"schdPsetId":9}}
```

### Set methods (control)

| Method | Description | Example Request |
|--------|------------|-----------------|
| `setPilot` | Set light state (color, temp, scene, on/off) | See below |
| `registration` | Register for heartbeat packets | `{"method":"registration","id":105,"params":{"phoneIp":"10.0.0.1","phoneMac":"aaaaaaaaaaaa","register":true}}` |
| `pulse` | Pulse effect | `{"method":"pulse","params":{"delta":-15,"duration":300}}` |
| `reboot` | Reboot bulb | `{"method":"reboot","params":{}}` |
| `reset` | Factory reset | `{"method":"reset","params":{}}` |

### Sync methods (heartbeats — sent BY the bulb)

| Method | Description |
|--------|------------|
| `syncPilot` | Periodic state broadcast |
| `syncUserConfig` | User config sync |
| `syncSystemConfig` | System config sync |
| `syncSchdPset` | Schedule preset sync |

## `setPilot` parameters

This is the primary control method. Params:

| Parameter | Type | Range | Description |
|-----------|------|-------|-------------|
| `state` | `Boolean` | `true`/`false` | On/off |
| `r` | `Int` | 0–255 | Red channel |
| `g` | `Int` | 0–255 | Green channel |
| `b` | `Int` | 0–255 | Blue channel |
| `c` | `Int` | 0–255 | Cool white LED |
| `w` | `Int` | 0–255 | Warm white LED |
| `dimming` | `Int` | 10–100 | Brightness percentage |
| `temp` | `Int` | 2200–6500 | Color temperature (Kelvin) |
| `sceneId` | `Int` | 1–35, 40 | Predefined scene ID |
| `speed` | `Int` | 20–200 | Dynamic scene speed (%) |
| `schdPsetId` | `Int` | — | Rhythm/schedule preset ID |

**Usage examples:**

```json
// Turn on with white at 50% brightness
{"method":"setPilot","params":{"state":true,"dimming":50,"temp":4000}}

// Set RGB color
{"method":"setPilot","params":{"r":255,"g":128,"b":0,"dimming":80}}

// Activate scene (e.g., Ocean = 1)
{"method":"setPilot","params":{"sceneId":1}}

// Turn off
{"method":"setPilot","params":{"state":false}}
```

## Capability (what a bulb supports)

Nothing on the wire literally says "this device has colour". The app resolves what a bulb supports
from the bulb's own reports, **ranges first**, caching the result on the bulb:

| Field | Method | Meaning |
|-------|--------|---------|
| `moduleName` | `getSystemConfig` | class hint only (`ESP03_SHTW1C_01`): `RGB` = colour + temperature, `TW`/`DDTW` = tunable white, `SOCKET`/`FANDIM`/anything else = dimmable white. Never overrides a reported range or channel |
| `cctRange` | `getModelConfig` (fw >= 1.22) | usable Kelvin window, 4-element `[min, warm default, cool default, max]` |
| `extRange`, `whiteRange` | `getUserConfig` (older firmware) | the Kelvin window when no `cctRange` is reported |
| `schdPsetId` | `getPilot` | the manufacturer Rhythm preset the bulb is following, when it reports one |

A bulb that reports none of these keeps every control: unknown is treated optimistically, so a
missing field can never cripple a bulb. The bulb is not a reliable validator (it may clamp silently
or answer `success` for a value it dropped), so the app clamps brightness to 10-100 and temperature
to the bulb's own window before every write (`BulbCapability`).

## Scene ID table

| ID | Scene | ID | Scene | ID | Scene |
|----|-------|----|-------|----|-------|
| 1 | Ocean | 13 | Cool White | 25 | Forest |
| 2 | Romance | 14 | Night Light | 26 | Deep Dive |
| 3 | Sunset | 15 | Plant Growth | 27 | Spring |
| 4 | Party | 16 | Spring | 28 | Summer |
| 5 | Fireplace | 17 | Summer | 29 | Fall |
| 6 | Cozy | 18 | Fall | 30 | Deepdive |
| 7 | Forest | 19 | Deepdive | 31 | Jungle |
| 8 | Pastel Colors | 20 | Jungle | 32 | Mojito |
| 9 | Wake Up | 21 | Mojito | 33 | Club |
| 10 | Bedtime | 22 | Club | 34 | Christmas |
| 11 | Warm White | 23 | Christmas | 35 | Halloween |
| 12 | Daylight | 24 | Halloween | 40 | Dim to Warm |

> **Note**: Scene IDs vary across bulb firmware versions. Query `getDevInfo` and cross-reference with the [pywizlight scenes.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py) for the canonical mapping. The app implements scenes 1–35 plus 40 (Dim to Warm).

## Discovery

Broadcast a `getPilot` or `registration` message to `255.255.255.255:38899` (or the subnet broadcast address). All WiZ bulbs on the LAN will respond with their state, including their MAC address.

```json
// Discovery broadcast
{"method":"registration","params":{"phoneIp":"<YOUR_IP>","phoneMac":"AAAAAAAAAAAA","register":false}}
```

**Critical: multi-NIC broadcast (Windows).** On Windows with multiple network adapters, `255.255.255.255` only goes out on the default route. The app enumerates all `NetworkInterface` instances and broadcasts on each subnet's broadcast address (`UdpSocketPool.jvm.kt`, NIC enumeration cached for 60s).

Discovery runs a 10s time-based loop (not a fixed iteration count). A per-IP subnet deep-scan fallback exists for bulbs that don't answer broadcasts, capped by `WizConstants.SUBNET_SCAN_CONCURRENCY`.

## Error codes

| Code | Meaning |
|------|---------|
| -32700 | Parse error |
| -32600 | Invalid request |
| -32601 | Method not found |
| -32602 | Invalid params — **also returned for valid parameters** when the WiZ app's local-communication scope is narrower than "Allow all controls" (Settings > Security > Allow local). A write this app clamped itself can only fail this way |
| -32603 | Internal error |

## Reference

- [pywizlight](https://github.com/sbidy/pywizlight) — most complete Python reference implementation.
