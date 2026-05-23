---
id: fix-android-native-layer
title: Fix Android Native Layer and Reinforce Communication
status: completed
created: 2026-05-23T18:41:00Z
completed_at: 2026-05-23T19:15:02.980Z
---

# Intent: Fix Android Native Layer and Reinforce Communication

## Goal

Fix the native android layer of the app, reinforce communication, update widgets and device control menu, implement new icons, add bulb grouping, add remaining Wiz API scenes, clamp temperature to 100 steps, and smooth slider vibration.

## Users

Android users of the WiZ Bulbous app who interact with the widget, device controls, and app UI.

## Problem

The native Android layer needs polish. Widgets and controls are missing the new icons. Grouping isn't supported, making it hard to control multiple bulbs (e.g., ceiling lights). Scenes are missing, temperature control is too granular, and sliders lack smooth haptics.

## Success Criteria

- New icons from `@[new_icons/android]` are implemented in widget and device control menu.
- Multiple bulbs can be grouped to share settings and act as one.
- All remaining Wiz API scenes are added and recognized.
- Temperature is clamped to 100 Kelvin steps (e.g., 2700, 2800).
- Haptic feedback on sliders is smoother and refactored for consistency.

## Constraints

- Must be implemented in Kotlin Compose Multiplatform `androidMain` and `commonMain`.

## Notes

None
