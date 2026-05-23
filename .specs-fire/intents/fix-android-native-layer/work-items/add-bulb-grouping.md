---
id: add-bulb-grouping
title: Add bulb grouping
intent: fix-android-native-layer
complexity: high
mode: validate
status: completed
depends_on: []
created: 2026-05-23T18:42:00Z
run_id: run-wiz-v3-jetpackcompose-013
completed_at: 2026-05-23T19:14:57.511Z
---

# Work Item: Add bulb grouping

## Description

Add grouping functionality so multiple bulbs (0..n) can be grouped together. The grouped bulbs should share settings and basically "act" as one bulb in the UI (useful for ceiling lights with multiple smart bulbs).

## Acceptance Criteria

- [ ] Users can create groups of bulbs.
- [ ] A group acts as a single entity in the UI (single toggle, single color/temp/dimming control).
- [ ] Any action applied to the group is propagated to all bulbs in the group.
- [ ] Group state is saved and restored correctly.

## Technical Notes

This requires changes in the `BulbRepository` to manage groups, and UI changes to display groups instead of individual bulbs when applicable. A new data structure might be needed to map groups to MAC addresses.

## Dependencies

(none)
