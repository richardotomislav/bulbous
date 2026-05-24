---
id: glance-widget-group-support
title: Update Glance Widget to Display Groups
intent: android-group-controls-revamp
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-24T13:02:00Z
run_id: run-wiz-v3-jetpackcompose-015
completed_at: 2026-05-24T11:09:55.800Z
---

# Work Item: Update Glance Widget to Display Groups

## Description

Update the Home Screen Glance widget UI and state flow to list both bulbs and groups as distinct entities. Bind toggle actions for groups to turn all underlying bulbs on or off simultaneously.

## Acceptance Criteria

- [ ] Widget accurately displays both single bulbs and grouped entities.
- [ ] UI visually differentiates a group from a single bulb.
- [ ] Tapping a group's toggle button correctly routes an action to turn on/off all bulbs in that group.
- [ ] Widget state updates reflect changes to groups correctly.

## Technical Notes

May need to update the `GlanceAppWidget`'s state repository observer to map both `bulbs` and `groups` into a unified list of list items for the widget UI.

## Dependencies

(none)
