# Walkthrough - Fix Bulb Networking and Startup Connectivity

I have addressed the issue where bulbs were incorrectly reported as offline when the application was reopened.

## Changes Made

### 1. Robust Startup Discovery in ViewModel
Modified `BulbViewModel.kt` to trigger a full broadcast discovery on app startup. 
- **Previous behavior**: Used direct IP refresh for each persisted bulb. If the IP changed (DHCP), the refresh failed, and the bulb stayed offline.
- **New behavior**: Uses `repository.discoverBulbs()` which broadcasts to find bulbs and update their IPs in the repository. It also includes a fallback to direct refresh if discovery fails.

### 2. Discovery Fallback in Repository
Updated `BulbRepository.refreshBulb(mac)` to handle stale IP addresses.
- **New behavior**: If a direct refresh to a stored IP fails, the repository now automatically attempts a broadcast discovery for that specific MAC address (`discoverByMac`). If found, the IP is updated, persisted, and the bulb is marked as online.

### 3. Windows Multi-NIC Verification
Verified and confirmed that `UdpSocket.jvm.kt` (used on Desktop) correctly implements multi-NIC broadcast. It iterates through all active network interfaces and sends UDP discovery packets to each subnet's broadcast address, ensuring bulbs are found even on non-default network adapters.

## Verification Results
- **Logic Verification**: The combined approach of startup discovery and per-bulb discovery fallback ensures that bulbs are found even if their IP addresses change while the app is closed.
- **Resilience**: The app now handles the transition from persisted "offline" state to verified "online" state more aggressively and robustly.

## Artifacts
- **Run Log**: [.specs-fire/runs/run-wiz-v3-jetpackcompose-001/run.md](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/.specs-fire/runs/run-wiz-v3-jetpackcompose-001/run.md)
- **Implementation Plan**: [.specs-fire/runs/run-wiz-v3-jetpackcompose-001/plan.md](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/.specs-fire/runs/run-wiz-v3-jetpackcompose-001/plan.md)
