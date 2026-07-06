---
id: run-wiz-v3-jetpackcompose-025
scope: batch
work_items:
  - id: amber-glow-theme-tokens
    intent: design-system-foundation
    mode: confirm
    status: completed
    current_phase: review
    checkpoint_state: approved
    current_checkpoint: plan
  - id: one-ui-control-components
    intent: design-system-foundation
    mode: confirm
    status: completed
    current_phase: review
    checkpoint_state: approved
    current_checkpoint: plan
  - id: real-glassmorphism-dialogs
    intent: design-system-foundation
    mode: confirm
    status: completed
    current_phase: review
    checkpoint_state: approved
    current_checkpoint: plan
  - id: shape-spacing-token-sweep
    intent: design-system-foundation
    mode: confirm
    status: completed
    current_phase: review
    checkpoint_state: approved
    current_checkpoint: plan
current_item: null
status: completed
started: 2026-07-05T23:04:32.312Z
completed: 2026-07-06T11:10:08.143Z
---

# Run: run-wiz-v3-jetpackcompose-025

## Scope
batch (4 work items)

## Work Items
1. **amber-glow-theme-tokens** (confirm) — completed
2. **one-ui-control-components** (confirm) — completed
3. **real-glassmorphism-dialogs** (confirm) — completed
4. **shape-spacing-token-sweep** (confirm) — completed


## Current Item
(all completed)

## real-glassmorphism-dialogs — Files Modified
- `ui/components/OneUiDialog.kt` — real haze-backed backdrop blur, `LocalHazeState`, `chipBorder` token border, `BulbousShapes.dialog` radius
- `App.kt` — removed whole-app ambient gradient wash; added `hazeSource` + `LocalHazeState` provider
- `ui/screens/ManageBulbsScreen.kt` — migrated 2 raw `AlertDialog` stragglers (`movingBulb`, `ReorderDialog`) to `OneUiDialog`; 1 status-dot token swap
- `ui/components/BulbCard.kt` — 1 status-dot token swap
- `ui/theme/ExtendedColors.kt` — added `statusOnline`/`statusOffline` tokens
- `gradle/libs.versions.toml`, `composeApp/build.gradle.kts` — added `dev.chrisbanes.haze` 1.7.2 (`haze` + `haze-materials`)

## real-glassmorphism-dialogs — Decisions
- haze 1.7.2 stable (not 2.0.0-alpha) — project only targets Android+JVM/Desktop, both fully supported by stable haze.
- `HazeState` shared via CompositionLocal across the `Dialog{}` boundary — safe because `HazeState` holds `GraphicsLayer` snapshots, not tied to composition locality (confirmed via upstream `HazeDialog.kt` deprecation notice).
- Status-dot swap scoped to exactly the 2 literal online/offline dot sites; `getSignalColor`/`getBulbColor`/bulb-off-gray left untouched (different semantic, out of scope).

## Files Created
(none)

## Files Modified
(see above)

## Decisions
(see above)


## Summary

- Work items completed: 4
- Files created: 3
- Files modified: 4
- Tests added: 61
- Coverage: 0%
- Completed: 2026-07-06T11:10:08.143Z
