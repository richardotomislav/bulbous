---
id: audit-tile-logic
title: Audit and Refine Quick Tile Logic
intent: android-native-stack-audit
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-05-15T18:47:25Z
run_id: run-wiz-v3-jetpackcompose-008
completed_at: 2026-05-15T18:50:29.281Z
---

# Work Item: Audit and Refine Quick Tile Logic

## Description

Perform a deep audit of `BulbousTileService.kt` to ensure perfect state aggregation and reliability during rapid interactions.

## Acceptance Criteria

- [ ] Tile aggregated state logic handles "no bulbs" and "mixed states" correctly with clear subtitles.
- [ ] Subtitle character pollution (if any) is identified and fixed using clean string resources.
- [ ] Rapid clicking the tile does not trigger redundant discovery or block the service thread.
- [ ] `TileService` lifecycle (start/stop listening) is verified to prevent memory leaks or stale collectors.

## Technical Notes

- Uses `qsTile.subtitle` which requires API 29+.
- Ensure `Dispatchers.IO` is used for the `toggleAll` operation.

## Dependencies

(none)
