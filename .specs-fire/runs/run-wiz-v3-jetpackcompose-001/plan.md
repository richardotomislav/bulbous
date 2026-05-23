# Implementation Plan - Fix Bulb Networking and Startup Connectivity

This plan covers the wide run for intent `fix-networking-startup`.

## Work Items in this Run
1. `repository-discovery-fallback` (confirm)
2. `viewmodel-startup-discovery` (autopilot)
3. `protocol-windows-multi-nic-check` (confirm)

---

## 1. Repository Discovery Fallback
**Goal**: Ensure bulbs are found even if their IP address has changed.

### Proposed Changes
#### [MODIFY] [BulbRepository.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt)
- In `refreshBulb(mac: String)`:
    - Wrap the direct `protocolCore.refreshBulb(oldBulb.ip, oldBulb.mac)` call in a way that detects failure.
    - If it fails (exception or `isFailure`), call `protocolCore.discoverByMac(mac)`.
    - If `discoverByMac` succeeds:
        - Update the bulb's IP address in the local state.
        - Mark the bulb as online.
        - Persist the updated IP by calling `saveAllBulbs()`.

---

## 2. Robust Startup Discovery
**Goal**: Proactively find bulbs on app start to avoid stale offline states.

### Proposed Changes
#### [MODIFY] [BulbViewModel.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt)
- In the `init` block:
    - Instead of (or in addition to) calling `repository.refreshAllBulbs()`, trigger `repository.discoverBulbs()`.
    - This will perform a broadcast discovery, which is more robust than direct IP refreshes for bulbs that might have moved.

---

## 3. Windows Multi-NIC Broadcast Verification
**Goal**: Ensure discovery works on Windows systems with multiple network interfaces.

### Proposed Changes
#### [MODIFY] [UdpSocketDesktop.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/desktopMain/kotlin/com/rtapps/bulbous/network/UdpSocketDesktop.kt)
- Inspect the `broadcast` implementation.
- Use `java.net.NetworkInterface.getNetworkInterfaces()` to enumerate all active interfaces.
- For each interface that is up and supports broadcast, send the UDP packet to its broadcast address.
- This fixes the issue where `255.255.255.255` only goes out on the default interface.

---

## Verification Plan
### Automated Tests
- Since it's a networking task, manual verification with real bulbs is primary.
- Unit tests for `BulbRepository` (if possible with mocks) to verify the fallback logic.

### Manual Verification
1.  Add a bulb, close the app.
2.  Change the bulb's IP (e.g., via router settings or by restarting the bulb if it's dynamic).
3.  Reopen the app.
4.  Verify that the bulb is discovered at the new IP and shown as "Online".
5.  On Windows, test with both Ethernet and Wi-Fi enabled to ensure discovery works across both.
