---
id: fix-invalid-vector-colors
title: Fix Invalid Vector Color Values
intent: android-crash-startup-fix
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-15T19:21:00Z
run_id: run-wiz-v3-jetpackcompose-011
completed_at: 2026-05-15T19:22:55.780Z
---

# Work Item: Fix Invalid Vector Color Values

## Description

Replace the invalid `currentColor` value with a standard hex color (`#FF000000`) in all identified vector drawable resources in `commonMain`. This will prevent the `IllegalArgumentException` during resource parsing on Android while allowing the icons to be tinted by the Compose UI.

## Acceptance Criteria

- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_standard.xml`.
- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_ceiling.xml`.
- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_floor.xml`.
- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_desk.xml`.
- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_wall.xml`.
- [ ] `currentColor` is replaced with `#FF000000` in `ic_bulb_strip.xml`.

## Technical Notes

The icons are tinted in `BulbCard.kt` using the `tint` parameter of the `Icon` composable. Using a black fill in the XML is safe as it will be overridden by the tint.

## Dependencies

(none)
