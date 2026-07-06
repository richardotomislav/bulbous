---
id: scene-tile-grid
title: Scene picker as gradient tile grid
intent: screen-redesign-calm-glow
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T18:23:59.601Z
---

# Work Item: Scene picker as gradient tile grid

## Description

Replace `SceneSelectionList` (BulbControlScreen.kt ~597-637) — currently a wall of 36 plain `FilterChip`s with zero hierarchy — with the mock's scene-tile grid: square gradient tiles, 3 columns, icon/emoji + label, grouped by category.

## Acceptance Criteria

- [ ] `ui/components/SceneTileGrid.kt`: `LazyVerticalGrid`-style layout (inside the existing scroll: use a fixed-height non-lazy grid or chunked Rows — NO nested lazy scrolling inside the screen's scroll container), 3 columns, square tiles ~80dp min, `card`-radius, each tile a subtle 2-stop gradient derived from the scene's character + white/ink label, selected tile ring in `primary`.
- [ ] Scenes grouped under small section headers: Whites (Warm White, Daylight, Cool White, Golden White, White Ambiance...), Moods (Cozy, Relax, Romance, Sunset, Bedtime, Candlelight...), Colors/Party (Ocean, Forest, Jungle, Party, Club, Disco-adjacent: Pulse, Rhythm, Stroboscope...), Seasonal (Christmas, Halloween, Diwali, Spring, Summer, Fall...), Functional (Wake Up, Focus, Plant Growth, Night Light, Dim to Warm, Alarm, TV Time if present). Map ALL existing scene ids from `BulbousConstants.kt`/scene list — none dropped; grouping mapping lives next to the scene definitions, not in the UI file.
- [ ] Per-scene gradient colors defined in one map alongside the grouping (e.g. Ocean → blue pair, Fireplace → orange/red pair, Forest → greens). Tasteful, muted (Calm direction) — max ~25% saturation backgrounds so labels stay legible in both themes.
- [ ] Selected scene state, tap-to-apply behavior, and haptics identical to current chips (verify `setScene` path unchanged).
- [ ] ES + EN scene names come from string resources (they already exist for chips — verify all 36 have both locales; add missing).
- [ ] Both platforms compile; before/after screenshots light+dark.

## Technical Notes

Screenshot 2 shows this is the worst-looking section in the app. Keep the grid data-driven: `data class SceneStyle(sceneId, category, gradient)` table. If some scene ids lack obvious categories, put them in Moods and note in run log.

## Dependencies

(cross-intent: design-system-foundation complete)
