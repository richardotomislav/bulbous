---
id: redesign-settings-screen
title: Redesign Settings Screen
intent: one-ui-redesign
complexity: low
mode: autopilot
status: completed
depends_on:
  - redesign-theme-foundations
  - redesign-dialogs-glassmorphism
created: 2026-05-28T16:21:00Z
run_id: run-wiz-v3-jetpackcompose-022
completed_at: 2026-05-29T01:07:46.222Z
---

# Work Item: Redesign Settings Screen

## Description

Refactor SettingsScreen settings items into rounded card lists with dividers, custom Switches matching One UI size rules, and glassmorphic dialogs.

## Acceptance Criteria

- [ ] Settings items are grouped inside rounded containers (16dp rounding only on top-most and bottom-most corners).
- [ ] Items are separated by a 1dp horizontal divider.
- [ ] Switches match One UI sizing specifications.
- [ ] Reset confirmation alert dialog uses frosted glassmorphism.

## Technical Notes

- Target file: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/SettingsScreen.kt`

## Dependencies

- redesign-theme-foundations
- redesign-dialogs-glassmorphism
