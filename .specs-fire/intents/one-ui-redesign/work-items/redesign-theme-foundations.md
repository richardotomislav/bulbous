---
id: redesign-theme-foundations
title: Redesign Theme and Visual Foundations
intent: one-ui-redesign
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-28T16:16:00Z
run_id: run-wiz-v3-jetpackcompose-020
completed_at: 2026-05-28T20:19:14.763Z
---

# Work Item: Redesign Theme and Visual Foundations

## Description

Define One UI 8.5 compliant colors, typography, shapes, and spacing in the theme system. Ensure that these are integrated properly as theme tokens.

## Acceptance Criteria

- [ ] Theme defines strict light and dark color schemes conforming to One UI specifications.
- [ ] Dark background is set to `#0D0D0D` and surface to `#1C1C1C`.
- [ ] Light background is set to `#F2F2F7` and surface to `#FFFFFF`.
- [ ] Accent Blue is defined as `#3478F6` and used for primary active states/sliders.
- [ ] Shapes specify radius-sm (12dp), radius-md (16dp), radius-lg (24dp), and radius-pill (50% / 9999dp).
- [ ] Typography roles (display, title, body, label) are configured with correct font weights and sp sizes.

## Technical Notes

- Target file: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/theme/Theme.kt`
- Keep existing code compatibility with `MaterialTheme` colorScheme structures.

## Dependencies

(none)
