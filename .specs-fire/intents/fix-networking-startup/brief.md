# Intent: Fix Bulb Networking and Startup Connectivity

## Goal
Resolve the issue where WiZ bulbs incorrectly appear as offline when the application is reopened. Ensure that the application accurately and quickly reflects the online status of all known bulbs upon startup.

## Context
- **Problem**: When the app is closed and reopened, bulbs are marked as offline by default and often stay that way.
- **Root Cause (Hypothesis)**: Bulbs are initialized as offline during loading. The initial refresh uses direct IPs which might be stale if DHCP reassigned them. There is no automatic fallback to discovery on startup if direct refresh fails.
- **Constraints**: Maintain low network overhead; avoid constant broadcasting; respect rate limits.

## Success Criteria
- [ ] Bulbs that are physically online appear as "Online" within seconds of app startup.
- [ ] Bulbs with changed IP addresses are automatically discovered and updated.
- [ ] Manual refresh triggers a full discovery if direct refresh fails.
- [ ] App is resilient to temporary network unavailability during startup.

## Technical Notes
- `BulbRepository.loadAllBulbs()` marks bulbs as offline initially.
- `BulbViewModel.init` triggers `refreshAllBulbs()`.
- Need to implement discovery fallback in `BulbRepository.refreshBulb` or a full discovery on startup.
- Multi-NIC broadcast on Windows must be handled (already in `UdpSocket` implementation presumably, but check).
