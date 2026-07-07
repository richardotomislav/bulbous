---
id: baseline-profile-setup
title: Baseline profile for Android startup and scroll
intent: codebase-optimization-sweep
complexity: medium
mode: confirm
status: completed
depends_on:
  - enable-release-minification
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-029
completed_at: 2026-07-07T15:05:10.888Z
---

# Work Item: Baseline profile for Android startup and scroll

## Description

No baseline/startup profile exists — no `androidx.baselineprofile` plugin, no `profileinstaller` dep, no `baseline-prof.txt`. Cold start and first-scroll jank left to interpreter/JIT.

Audit finding (verified): project root has no baseline-profile module. Severity MED, effort L.

## Acceptance Criteria

- [ ] `:baselineprofile` module with AndroidX Baseline Profile plugin + macrobenchmark generator (startup + bulb-list scroll journey)
- [ ] `profileinstaller` dependency in composeApp
- [ ] Generated profile bundled in release build (verify merged `baseline-prof.txt` in APK)
- [ ] Startup macrobenchmark numbers before/after recorded in walkthrough (best effort — needs physical device or gradle-managed device)

## Technical Notes

Needs device/emulator (gradle-managed device works). Run AFTER minification lands — profile generation against final release bytecode. If no device available at execution time, wire everything and document generation command; don't block the intent on hardware.

## Dependencies

- enable-release-minification
