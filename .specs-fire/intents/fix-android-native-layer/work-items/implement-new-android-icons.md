---
id: implement-new-android-icons
title: Implement new Android icons
intent: fix-android-native-layer
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-23T18:42:00Z
run_id: run-wiz-v3-jetpackcompose-013
completed_at: 2026-05-23T18:47:28.698Z
---

# Work Item: Implement new Android icons

## Description

Look at the widget, device control android menu, and implement the new icons for the app located in `new_icons/android`.

## Acceptance Criteria

- [ ] The new icons are integrated into the Android widget (`GlanceAppWidget` or similar).
- [ ] The new icons are integrated into the device controls (`ControlsProviderService`).
- [ ] Visual verification of the correct icons being displayed.

## Technical Notes

Need to verify the path of `new_icons/android` and move/copy the assets into `androidMain/res/drawable` as needed. Ensure to update `android.service.controls.ControlsProviderService` icons and Widget resources.

## Dependencies

(none)
