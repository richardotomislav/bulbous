---
id: add-missing-wiz-scenes
title: Add missing WiZ scenes
intent: fix-android-native-layer
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-23T18:42:00Z
run_id: run-wiz-v3-jetpackcompose-013
completed_at: 2026-05-23T19:04:59.646Z
---

# Work Item: Add missing WiZ scenes

## Description

Add the rest of the scenes of the WiZ API. The app needs to recognize if the scenes are set from another app or if it receives unknown scene IDs (from 1 to 35).

## Acceptance Criteria

- [ ] All 35 standard scenes are mapped and have proper titles.
- [ ] If a bulb is on a specific scene, the app correctly displays the scene name based on the `sceneId`.

## Technical Notes

Consult `AGENTS.md` section 3.5 for the Scene ID table mapping. Ensure `sceneId` to string/resource mappings are fully covered in `commonMain`.

## Dependencies

(none)
