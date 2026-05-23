# Implementation Plan: run-wiz-v3-jetpackcompose-004

This run focuses on auditing, polishing, and cleaning up the WiZ Bulb Controller application across 4 work items.

## Work Item 1: fix-ui-string-mismatches (autopilot)
- **Goal**: Correct the mismatched string resource in `BulbControlScreen.kt`.
- **Changes**:
    - Modify `BulbControlScreen.kt` line 170 to use a bulb-specific toggle string (or dynamic state string).
    - Check if `Res.string.toggle` exists or use `Res.string.turn_on` / `Res.string.turn_off`.
- **Verification**: Code analysis and compilation.

## Work Item 2: optimize-jvm-wifi (autopilot)
- **Goal**: Optimize `WifiManager.jvm.kt` to reduce `netsh` process spawning.
- **Changes**:
    - Add a private `cachedInfo` and `lastUpdateTime` to `WifiManager`.
    - Implement a 5-second TTL for Wi-Fi info.
- **Verification**: Log monitoring (if possible) or code verification of logic.

## Work Item 3: robust-repository-globals (confirm)
- **Goal**: Improve error handling in `BulbRepository.kt` for global actions.
- **Changes**:
    - Refactor `toggleAll`, `setGlobalBrightness`, `setGlobalTemperature`, `setGlobalScene`, `setGlobalColor`.
    - Collect `Result` from all parallel jobs.
    - Return `Result.failure` if all bulbs fail, or `Result.success` with a warning log if some fail.
- **Verification**: Reviewing the error propagation logic.

## Work Item 4: workspace-pollution-cleanup (autopilot)
- **Goal**: Remove redundant files from root.
- **Changes**:
    - Delete `audit_*.md`.
    - Delete `CODEBASE_AUDIT_SUMMARY.md`.
    - Delete `FINAL_FIXES_SUMMARY.md`.
    - Delete `FIXES_SUMMARY.md`.
    - Delete `compile.log`.
    - Delete `session-ses_2173.md`.
    - Delete `logo_test.jpg`.
- **Verification**: `ls` command to confirm deletion.

## Implementation Checklist
- [ ] Fix strings in `BulbControlScreen.kt`
- [ ] Optimize `WifiManager.jvm.kt`
- [ ] Refactor `BulbRepository.kt` global methods
- [ ] Cleanup root files
- [ ] Run compilation test
- [ ] Generate walkthrough
