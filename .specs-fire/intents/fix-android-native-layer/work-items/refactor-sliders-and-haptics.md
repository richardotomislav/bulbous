---
id: refactor-sliders-and-haptics
title: Refactor sliders and haptics
intent: fix-android-native-layer
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-23T18:42:00Z
run_id: run-wiz-v3-jetpackcompose-013
completed_at: 2026-05-23T19:08:07.543Z
---

# Work Item: Refactor sliders and haptics

## Description

Add a clamp of temperature to 100 steps (e.g., 2700, 2800) to avoid too much granularity. Additionally, make vibration smoother when using any sliders. Consider refactoring so each slider is essentially the same component.

## Acceptance Criteria

- [ ] Temperature slider steps in increments of 100 Kelvin.
- [ ] Sliders produce smooth and non-stuttery haptic feedback when sliding.
- [ ] Slider components are refactored into a reusable, common composable.

## Technical Notes

May involve modifying the composable that renders sliders in `commonMain` or `androidMain` (if using platform-specific haptics). Throttle the haptic feedback events so it feels smooth.

## Dependencies

(none)
