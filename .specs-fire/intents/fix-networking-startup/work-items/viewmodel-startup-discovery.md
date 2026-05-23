# Work Item: viewmodel-startup-discovery

## Description
Update the initialization logic in `BulbViewModel` to favor broadcast discovery on startup. Direct refreshes are fast but fragile; discovery is more robust for finding bulbs that have moved IPs.

## Acceptance Criteria
- [ ] `BulbViewModel.init` launches a full discovery (`repository.discoverBulbs()`) on startup.
- [ ] Direct refreshes are still performed as a fast-path if discovery is slow.
- [ ] The "Initializing" state accurately reflects the startup connectivity check.

## Complexity
Low

## Mode
Autopilot
