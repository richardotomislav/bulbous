---
id: filter-hidden-bulbs
title: Filter hidden bulbs across all platform integrations and global actions
intent: fix-hidden-bulb-leaks
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-24T01:51:00Z
run_id: run-wiz-v3-jetpackcompose-014
completed_at: 2026-05-23T23:55:08.936Z
---

# Work Item: Filter hidden bulbs across all platform integrations and global actions

## Description

Implement filtering of hidden bulbs in Desktop Tray, Android Glance widgets, Device Controls, Quick Settings tiles, and global repository actions.

## Acceptance Criteria

- [ ] Desktop tray shows only non-hidden bulbs in the active home.
- [ ] Android widgets show only non-hidden bulbs in the active home.
- [ ] Android Device Controls only publish non-hidden bulbs.
- [ ] Android Quick Settings tile count only active/total non-hidden bulbs in the active home.
- [ ] Global repository actions (toggleAll, setGlobalBrightness, setGlobalTemperature, setGlobalScene, setGlobalColor) only affect non-hidden bulbs.

## Technical Notes

(none)

## Dependencies

(none)
