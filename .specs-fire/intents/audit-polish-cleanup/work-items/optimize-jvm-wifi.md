# Work Item: optimize-jvm-wifi

## Description
Optimize the JVM implementation of `WifiManager` to reduce the frequency of spawning `netsh` processes for BSSID/SSID detection. Implement a simple caching mechanism (e.g., 5-10 second cache).

## Acceptance Criteria
- [ ] `WifiManager.jvm.kt` implements caching for `netsh` output.
- [ ] Process spawning is significantly reduced during the 20s detection loop.

## Complexity
Medium

## Mode
autopilot
