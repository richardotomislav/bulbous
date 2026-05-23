# Work Item: repository-discovery-fallback

## Description
Modify `BulbRepository.refreshBulb` to attempt a broadcast discovery for a specific MAC address if the direct IP refresh fails or times out. This ensures that bulbs with changed IPs are found without manual intervention.

## Acceptance Criteria
- [ ] `refreshBulb` catches network exceptions and failed results from direct IP refresh.
- [ ] If direct refresh fails, it calls `protocolCore.discoverByMac(mac)`.
- [ ] If `discoverByMac` succeeds, the bulb's IP is updated in the repository and marked as online.
- [ ] The updated IP is persisted to storage.

## Complexity
Medium

## Mode
Confirm
