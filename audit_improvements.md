# Codebase Audit & Improvement Suggestions - WiZ Bulb Controller

## 1. UDP Discovery & Communication Optimizations

### 1.1 Parallelize Subnet Scanning
Current `WizProtocol.scanSubnet` iterates sequentially through 1-254 IPs, waiting for a timeout on each.
- **Problem:** This makes full subnet scanning extremely slow (minutes).
- **Suggestion:** Use coroutines to scan multiple IPs in parallel (e.g., chunks of 10-20 IPs) with a small delay between chunks to avoid network congestion.

### 1.2 Passive Discovery (Heartbeat Listener)
The app currently relies on active broadcast discovery.
- **Problem:** New bulbs added to the network or bulbs that missed a broadcast won't appear until the next manual refresh.
- **Suggestion:** Implement a background listener on UDP port 38900. WiZ bulbs periodically broadcast `syncPilot` heartbeats. This allows the app to discover bulbs and update their status "passively" without sending requests.

### 1.3 Throttling Adjustments
`WizConstants.SLIDER_THROTTLE_MS` is set to 40ms.
- **Problem:** This is too aggressive (25 requests per second). Many WiZ bulbs struggle with high-frequency UDP commands, leading to dropped packets or internal rate limiting.
- **Suggestion:** Increase the slider debounce to 100ms or 150ms. This is still responsive to the user but significantly reduces network traffic and bulb stress.

---

## 2. UI/UX Enhancements (Material 3)

### 2.1 Better Layout for Global Controls
The `GlobalControlsCard` is prominently placed at the top of the bulb list.
- **Problem:** It takes up significant vertical space, pushing the actual bulb list down.
- **Suggestion:** Move Global Controls to a `ModalBottomSheet` accessible via a dedicated FAB or a top bar action. Alternatively, use a collapsible `Card` or a separate "Rooms/Groups" tab.

### 2.2 Modern Color Selection
The current color picker is a full-screen overlay.
- **Problem:** It feels disconnected from the main UI flow.
- **Suggestion:** Use a `ModalBottomSheet` for color and scene selection. This follows Material 3 patterns more closely and keeps the user in the context of the bulb they are controlling.

### 2.3 Grouping & Room Organization
Bulbs are currently displayed in a flat list.
- **Problem:** Hard to manage as the number of bulbs grows.
- **Suggestion:** Implement UI support for "Rooms" or "Zones". The `MeshNetworkManager` already contains grouping logic that could be exposed in the UI to allow users to toggle entire rooms at once.

### 2.4 Visual Feedback & Shimmer
- **Suggestion:** Replace the simple `CircularProgressIndicator` during discovery with a "Shimmer" effect on placeholder bulb cards. This provides a more polished "loading" experience.

---

## 3. Abstractions & Design Patterns

### 3.1 Dependency Injection (DI)
The project lacks a formal DI framework.
- **Problem:** `BulbViewModel` and `BulbRepository` manually instantiate dependencies, making testing and platform-specific overrides harder.
- **Suggestion:** Integrate **Koin** (Multiplatform-friendly). This would simplify passing the `BulbRepository` between Android's `Activity`, `TileService`, and `WidgetProvider`.

### 3.2 Decouple WizProtocol
`WizProtocol` is currently a "God Object" implementing Core, Control, and Discovery interfaces.
- **Problem:** High complexity and difficult to maintain.
- **Suggestion:** Split it into specialized services:
    - `DiscoveryService`: Handles active broadcasts and subnet scanning.
    - `HeartbeatService`: Listens for passive status updates.
    - `ControlService`: Handles sending commands and managing retries.

### 3.3 Improve Coroutine Scope Management
`BulbRepository` frequently creates new scopes using `CoroutineScope(Dispatchers.IO).launch`.
- **Problem:** Potential for "leaked" jobs and lack of structured concurrency.
- **Suggestion:** Provide a `CoroutineScope` to the repository via the constructor (managed by the DI container or the Application lifecycle) or use `supervisorScope` for fire-and-forget operations within suspending functions.

### 3.4 Clarify Mesh Logic
The `MeshNetworkManager.sendGroupCommand` only sends a command to a "primary" bulb.
- **Problem:** Standard WiZ bulbs do not propagate local UDP commands to peers. This logic might result in only one bulb in a group changing its state.
- **Suggestion:** Review the "mesh" implementation. If standard bulbs are used, the repository should iterate and send commands to all IPs in the group (which it currently does in `toggleAll`, but not via `MeshNetworkManager`).

---

## 4. Performance & Reliability

### 4.1 Batching Commands
When toggling many bulbs at once (Global Toggle).
- **Suggestion:** Add a very small delay (e.g., 5-10ms) between commands in the loop to prevent saturating the local router's UDP buffer, which can happen if 20+ commands are sent in the same millisecond.

### 4.2 State Inconsistency Fix
- **Suggestion:** When a command is successfully sent, update the local state immediately (optimistic UI), but also trigger a `getPilot` refresh after 500ms to confirm the bulb actually applied the change, as UDP is connectionless and doesn't guarantee the bulb processed the JSON correctly even if the packet was received.
