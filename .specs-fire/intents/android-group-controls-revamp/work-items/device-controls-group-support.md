---
id: device-controls-group-support
title: Add Group Support to Device Controls
intent: android-group-controls-revamp
complexity: high
mode: validate
status: completed
depends_on: []
created: 2026-05-24T13:02:00Z
run_id: run-wiz-v3-jetpackcompose-016
completed_at: 2026-05-24T11:12:28.643Z
---

# Work Item: Add Group Support to Device Controls

## Description

Update `ControlsProviderService` to emit both individual bulbs and groups as system device controls. Leverage `ToggleRangeTemplate` for groups (handling both `BooleanAction` and `FloatAction`) so users can toggle state and adjust brightness simultaneously for the entire group.

## Acceptance Criteria

- [ ] `createPublisherForAllAvailable` emits stateless controls for both bulbs and groups.
- [ ] `createPublisherFor` yields live state updates for both single bulbs and groups.
- [ ] Groups use `ToggleRangeTemplate` for control layout.
- [ ] `performControlAction` successfully routes `BooleanAction` and `FloatAction` to all bulbs in a targeted group.
- [ ] Groups and individual bulbs are visually distinct (e.g. through Subtitles or distinct icons).

## Technical Notes

Need to carefully handle the publisher logic when any bulb in a group changes state, so the group control updates appropriately (e.g., if one bulb turns off, does the group show off?). We should define a clear state aggregation rule for groups (like "if any on, group is on").

## Dependencies

(none)
