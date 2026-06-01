---
id: redesign-manage-bulbs-screen
title: Redesign Manage Bulbs Screen
intent: one-ui-redesign
complexity: medium
mode: confirm
status: completed
depends_on:
  - redesign-theme-foundations
  - redesign-dialogs-glassmorphism
created: 2026-05-28T16:20:00Z
run_id: run-wiz-v3-jetpackcompose-021
completed_at: 2026-05-29T01:01:03.699Z
---

# Work Item: Redesign Manage Bulbs Screen

## Description

Refactor ManageBulbsScreen to replace tab rows with One UI segmented slide navigation tabs and group home/group/bulb items inside formatted lists with rounded borders and separators.

## Acceptance Criteria

- [ ] Segmented tab bar uses a fully rounded pill container with an active pill background that slides or highlights the selection.
- [ ] Homes and groups are displayed within grouped cards (0 vertical gap between items, shared border, rounded only on top-most and bottom-most items).
- [ ] List items are separated by a 1dp divider.
- [ ] Add Bulb fields and Manual IP entry cards are formatted as rounded containers (`radius-md` 16dp).
- [ ] Interactive dialogs (create home, create group, move home) use glassmorphism.

## Technical Notes

- Target file: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ManageBulbsScreen.kt`
- Tabs must toggle correctly between "Manage" and "Add Bulbs".

## Dependencies

- redesign-theme-foundations
- redesign-dialogs-glassmorphism
