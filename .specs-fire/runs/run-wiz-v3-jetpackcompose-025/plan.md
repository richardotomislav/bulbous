---
run: run-wiz-v3-jetpackcompose-025
work_item: amber-glow-theme-tokens (item 1 of 4)
intent: design-system-foundation
mode: batch (confirm ×4, full-auto policy — plan checkpoints auto-approved per user 2026-07-05)
approved_at: auto
---

# Implementation Plan: Run 025 — Calm+Glow Design System Foundation

Execution order: amber-glow-theme-tokens → one-ui-control-components → real-glassmorphism-dialogs → shape-spacing-token-sweep. Sonnet implementer agents; gates = 61 tests + both compile targets per item; visual verification via desktop screenshots where feasible.

## Work Item: amber-glow-theme-tokens

### Approach
Rebuild ui/theme/ around the approved amber Calm+Glow palette (exact tokens in the work item, extracted from the Claude Design export): M3 colorScheme swap, ExtendedColors CompositionLocal for non-M3 tokens (ink2/ink3/trackInactive/switchOff/chip/chipBorder/accentWeak/glow), temperature gradient stops single-sourced, pill+squircle shape tokens, Hanken Grotesk bundled via composeResources.

### Files to Create
composeResources/font/ (Hanken Grotesk TTFs 400/500/600/700/800), ui/theme/ExtendedColors.kt (or inside Theme.kt)

### Files to Modify
ui/theme/Theme.kt (palette + typography fontFamily), ui/theme/Shapes.kt (card 20dp, dialog 24dp, pill, squircle)

### Tests
61 green; both compiles; light+dark screenshots noted for run log.

---

## Work Item: one-ui-control-components (item 2 of 4)

### Approach
Build BulbousSwitch (51×31 anatomy, token colors), BulbousSlider (5dp pill track, ringed thumb, gradient variant from TemperatureGradientStops, absorbs HapticControlSlider haptics), shared BrightnessSliderControl (dedupes BulbCard + BulbControlScreen), SquircleIconBox. Replace all call sites; grep-zero hardcoded track grays outside theme.

### Files to Create
ui/components/BulbousSwitch.kt, BulbousSlider.kt, SquircleIconBox.kt (BrightnessSliderControl inside BulbousSlider.kt or own file)

### Files to Modify
SettingsScreen.kt (×4 switches), BulbListScreen.kt (GlobalControlsCard switch+slider), BulbControlScreen.kt (switches, sliders, temp gradient bar), BulbCard.kt (slider, icon box), ManageBulbsScreen.kt (GroupIconOption), BulbListScreen EmptyState

*(Plan sections for item 4 appended as it starts.)*

---

## Work Item: real-glassmorphism-dialogs (item 3 of 4)

### Approach
Replace `OneUiDialog`'s flat translucent "glass" with REAL backdrop blur using `dev.chrisbanes.haze` 1.7.2 (stable; verified via upstream docs/API dump that it supports Android + JVM/Desktop Skiko, both targets this project builds). Root content in `App.kt` becomes the blur SOURCE (`Modifier.hazeSource`); `OneUiDialog` becomes the sole EFFECT consumer (`Modifier.hazeEffect`) via a shared `HazeState` hoisted through a new `LocalHazeState` CompositionLocal — `HazeState` holds `GraphicsLayer` snapshots, not composition-tree position, so the `Dialog{}` (separate window/subtree) can safely reference the same instance. Remove the whole-app ambient gradient wash from `App.kt` entirely; `isGlassmorphismEnabled` now only toggles `hazeState.blurEnabled` (on) vs. a flat translucent + glow-tinted fallback (off, or no `HazeState` provided e.g. previews). Migrate 2 raw `AlertDialog` stragglers found in `ManageBulbsScreen.kt` (`movingBulb` picker, `ReorderDialog`) to `OneUiDialog`.

### Files to Create
(none — reused OneUiDialog.kt as the blur host + CompositionLocal owner)

### Files to Modify
`ui/components/OneUiDialog.kt` (haze-backed real blur + fallback, `chipBorder` token border, `BulbousShapes.dialog` radius), `App.kt` (remove ambient gradient wash lines ~91-120, add `hazeSource`/`LocalHazeState` provider), `ui/screens/ManageBulbsScreen.kt` (migrate `movingBulb` `AlertDialog` and `ReorderDialog`'s `AlertDialog` to `OneUiDialog`; `ReorderDialog` gained `isGlassmorphismEnabled` param), `gradle/libs.versions.toml` + `composeApp/build.gradle.kts` (add `dev.chrisbanes.haze:haze` + `haze-materials` 1.7.2 to commonMain).

### Tests
61 green; both compile targets (`compileDebugKotlin` Android, `compileKotlinJvm` desktop) BUILD SUCCESSFUL; `:composeApp:run` launched cleanly, no exceptions on startup (native Windows GUI, no web-preview screenshot surface for a Swing/Skiko window).

### Job B (folded in): status-color tokens
Added `statusOnline`/`statusOffline` to `ExtendedColors` (light: #4CAF50/#9E9E9E, dark: #66BB6A/#9E9E9E). Swapped the 2 literal status-dot sites (`BulbCard.kt` signal-icon offline tint, `ManageBulbsScreen.kt` `ManagedBulbCardContent` online/offline dot) to the new tokens. Left `getSignalColor`/`getBulbColor`/`BulbControlScreen` bulb-off-gray untouched — different semantic (signal strength / bulb display color), out of scope per the "don't touch beyond the status-dot swap" constraint.
