---
id: quick-settings-group-support
title: Update Quick Settings TileService for Groups
intent: android-group-controls-revamp
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-24T13:02:00Z
run_id: run-wiz-v3-jetpackcompose-015
completed_at: 2026-05-24T11:07:37.581Z
---

# Work Item: Update Quick Settings TileService for Groups

## Description

Refactor the Quick Settings `TileService` (`BulbousTileService`) to support the new grouping features. Ensure that groups can be selected or toggled alongside individual bulbs, and actions are correctly routed to all member bulbs within the group.

## Acceptance Criteria

- [ ] `TileService` properly enumerates groups in addition to single bulbs (if applicable based on user selection or app logic).
- [ ] Toggling a group via Quick Settings updates the state of all member bulbs simultaneously.
- [ ] Visual labeling correctly identifies when the user is controlling a group vs a single bulb.

## Technical Notes

The TileService needs to fetch both bulbs and groups from the `BulbRepository` or persistence layer.

## Dependencies

(none)
