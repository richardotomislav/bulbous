# WiZ Bulb Controller - Codebase Audit (Bug Hunter Report)

This document outlines the findings of a comprehensive codebase audit focused on bugs, race conditions, logic errors, and protocol violations.

## 1. Critical & High Priority Bugs

### 1.1 Deadlock in MeshNetworkManager (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/network/MeshNetworkManager.kt`
**Description:** The method `discoverMeshNetworks` is annotated with `mutex.withLock`. Inside this lock, it calls `removeGroup`, `createGroup`, and `addBulbToGroup`, all of which ALSO attempt to acquire the same `mutex.withLock`. Since Kotlin `Mutex` is not reentrant, this will cause a permanent deadlock as soon as discovery finds more than one bulb on the same subnet.
**Impact:** Discovery of mesh networks will hang the application.

### 1.2 UDP Response Cross-talk (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`
**Description:** `sendCommand` acquires a socket from `UdpSocketPool` and calls `receive()`. However, `UdpSocket` (both Android and JVM) does not use `connect(address, port)`, meaning it will receive ANY UDP packet arriving on its local ephemeral port. If multiple bulbs are sending heartbeats (SyncPilot) or if multiple commands are in flight using different sockets from the pool, a socket might receive a packet from the wrong bulb or a late response from a previous command. The code does not verify the `id` field in the JSON response or the sender's IP address.
**Impact:** Intermittent logic errors where a command success is reported based on the wrong bulb's response.

### 1.3 Discovery Limit (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizConstants.kt`
**Description:** `DISCOVERY_ATTEMPTS` is set to `5`.
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`
**Description:** The `discover()` method loop runs exactly `DISCOVERY_ATTEMPTS` times.
**Impact:** On networks with more than 5 bulbs, only the first 5 to respond will ever be discovered. This is a severe protocol implementation error.

### 1.4 Fire-and-Forget Repository Operations (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt`
**Description:** Methods like `refreshAllBulbs`, `toggleAll`, and all `setGlobal*` methods launch coroutines in a newly created `CoroutineScope(Dispatchers.IO)` and return `Result.success(Unit)` immediately.
**Impact:** 
1. The UI/ViewModel is notified of "success" before any network operation even starts.
2. If the network operations fail, the UI state (which was optimistically updated) is never reverted.
3. The newly created `CoroutineScope` is never cancelled, potentially leading to job leaks.
4. UI stays in an inconsistent state relative to the physical bulbs.

### 1.5 Infinite Publisher in Controls Service (Confirmed)
**File:** `composeApp/src/androidMain/kotlin/com/example/wiztroller/controls/WizControlsService.kt`
**Description:** `createPublisherForAllAvailable` uses `repository.bulbs.collect`. This flow never completes. The Android documentation for `ControlsProviderService` expects this publisher to emit all available controls and then complete.
**Impact:** Potential resource drain or unexpected behavior in Android's Device Controls system.

---

## 2. UI & UX Issues (Medium Priority)

### 2.1 Slider "Snap-back" (Fighting State) (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/components/BulbCard.kt` & `BulbControlScreen.kt`
**Description:** Local slider state (`localDimming`) is synchronized with `bulb.dimming` via a `LaunchedEffect` or conditional check. If a network response arrives while the user is still dragging the slider, the slider will "snap" back to the bulb's last known state, fighting the user's input.
**Impact:** Poor user experience, especially on laggy networks.

### 2.2 Global Slider Jitter (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbListScreen.kt`
**Description:** The `LaunchedEffect(bulbs)` overwrites `globalBrightness` and `globalTemp` every time ANY bulb state changes. If a user is dragging a global slider and one bulb responds, the slider will jump to the current average value of all bulbs, interrupting the drag.
**Impact:** Frustrating UX when controlling multiple bulbs.

### 2.3 Sequential Toggling in TileService (Confirmed)
**File:** `composeApp/src/androidMain/kotlin/com/example/wiztroller/tile/WizTileService.kt`
**Description:** `onClick` iterates through bulbs and calls `repository.toggleBulb(bulb.mac)` sequentially. Each call is a suspend function that waits for network timeout/retries.
**Impact:** If the user has 10 bulbs and some are offline, the Quick Settings tile will hang for many seconds before completing the operation.

---

## 3. Resource & Stability Issues (Low Priority)

### 3.1 HttpLogServer Coroutine Leak (Confirmed)
**File:** `composeApp/src/androidMain/kotlin/com/example/wiztroller/HttpLogServer.android.kt`
**Description:** Launches a new coroutine for every single TCP connection without any limiting or proper cleanup of the individual request jobs.
**Impact:** Potential memory pressure if exposed to many requests or a malicious scanner on the LAN.

### 3.2 Unclamped Color Mapping (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/components/BulbCard.kt`
**Description:** `Color(bulb.r!! / 255f, ...)` does not clamp the resulting float. If `bulb.r` is somehow > 255 or < 0 (due to protocol quirks or bad data), this could crash the Compose runtime on certain platforms.
**Impact:** Potential runtime crash.

### 3.3 UDP Socket Exhaustion (Suspected)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt`
**Description:** `refreshAllBulbs` launches parallel refreshes for all bulbs. Each one acquires a socket. The pool creates new sockets if none are available. 
**Impact:** If a user has 100+ bulbs, this could hit the "too many open files" limit on Android.

---

## 4. Protocol Violations

### 4.1 Broadcast Unregistration (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`
**Description:** `unregisterFromHeartbeats` sends a broadcast to port 38899. While functional, it's safer and more efficient to send this directly to the known bulb IP to avoid waking up every bulb on the network.

### 4.2 Missing ID validation (Confirmed)
**File:** `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`
**Description:** The protocol specifies an `id` field in the JSON for matching requests to responses. The implementation populates it in some places but never validates it in `receive()`.
**Impact:** Contributes to the "UDP Response Cross-talk" bug.
