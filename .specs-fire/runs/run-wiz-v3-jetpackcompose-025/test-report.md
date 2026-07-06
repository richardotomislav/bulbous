---
run: run-wiz-v3-jetpackcompose-025
scope: batch
---

# Test Report: Run 025

## Work Item: amber-glow-theme-tokens

### Test Results
- `:composeApp:jvmTest` 61/61; both compile targets BUILD SUCCESSFUL; `:composeApp:run` launched, no font-load exceptions.

### Acceptance Criteria Validation
- M3 colorScheme per token tables (primary #FF8A00/#FF9D2E, surfaces, onPrimary #1A1206 dark, outline 7%/8%) — PASS
- ExtendedColors CompositionLocal (ink2/ink3/trackInactive/switchOff/chip/chipBorder/accentWeak/glow) + BulbousTheme.colors accessor — PASS
- TemperatureGradientStops single-sourced (#FF8A3D→#7FC8FF, 5 stops) — PASS
- Shapes: card 20dp / dialog 24dp / pill / squircle 31% via BulbousShapes; medium/extraLarge mapped — PASS
- Hanken Grotesk 400-800 bundled + OFL license; all 15 Typography slots — PASS (statics instanced from upstream variable font via fonttools; weight metadata verified per file)
- No screen changes; 8 deprecated aliases left for sweep item (grep confirmed none load-bearing) — PASS
- Light+dark screenshots: DEFERRED to screen-redesign runs (no side-by-side preview surface yet) — flagged gap

### Notes
Review flag: `object BulbousTheme` coexists with `@Composable fun BulbousTheme` (legal, unusual) — revisit naming in sweep item.

---

## Work Item: real-glassmorphism-dialogs

### Test Results
- `:composeApp:jvmTest` 61/61 PASS; `:composeApp:compileDebugKotlin` (Android) BUILD SUCCESSFUL; `:composeApp:compileKotlinJvm` (desktop) BUILD SUCCESSFUL — single combined gate run, no `--rerun-tasks`.
- `:composeApp:run` launched; log shows clean startup (`AppInitializer`, `BulbViewModel` foreground refresh) with zero exceptions; stopped after confirming stable run. No web-preview screenshot surface exists for a native Swing/Skiko window, so visual confirmation is log-based (no crash) rather than a screenshot — noted as a gap same as the deferred light/dark screenshots from item 1.

### Acceptance Criteria Validation
- `OneUiDialog` real background blur where supported — PASS. Used `dev.chrisbanes.haze:haze` 1.7.2 (+ `haze-materials`, unused directly but added per plan; kept for future `HazeMaterials` styles). Verified via upstream docs/API dump: Android 13+ full hardware blur, Android 12/12L mask-based fallback (haze-internal), Android <12 and JVM/Desktop (Skiko) both draw through Skia directly so haze runs "in its optimal environment" on our exact two build targets (androidTarget + jvm). No iOS/wasm targets in this project, so no gap there.
- Dialog surface: translucent surface over blur, alphas unchanged (dark 0xCC1C1C1C / light 0xBFF0EBF5), border replaced with `BulbousTheme.colors.chipBorder` token (was hardcoded 0x1FFFFFFF/0x14000000), radius `BulbousShapes.dialog` (24dp) — PASS.
- `App.kt` whole-app ambient gradient wash (~lines 91-120) REMOVED — PASS. Replaced with flat `MaterialTheme.colorScheme.background` fill + `Modifier.hazeSource(hazeState)` marking it as the blur SOURCE only (never itself blurred/tinted). `isGlassmorphismEnabled` now solely drives `rememberHazeState(blurEnabled = ...)` (blur on/off) and the dialog-side flat-fallback branch — confirmed no other reads of the old gradient-wash modifier remain.
- Every dialog inherits — PASS. `RenameDialog`, `AddBulbDialog`, `HomeDialog`, `GroupDialog`, `OneUiAlertDialog` call sites in `ManageBulbsScreen.kt`/`SettingsScreen.kt` already routed through `OneUiDialog`. Found + migrated 2 stragglers bypassing it: `movingBulb` picker `AlertDialog` (ManageBulbsScreen.kt) and `ReorderDialog`'s `AlertDialog` (ManageBulbsScreen.kt) — both now `OneUiDialog`, `ReorderDialog` gained an `isGlassmorphismEnabled` parameter wired from its call site. Grep-confirmed zero raw `AlertDialog(`/`Dialog(` remain outside `OneUiDialog.kt`'s own base `Dialog{}` primitive.
- Both platforms compile — PASS (see Test Results). Legibility over busy scrolled lists not screenshot-verified (no GUI screenshot tool available for the native window) — flagged as a gap, consistent with item 1's deferred screenshot gap.

### Platform Fallback Matrix
| Platform | Blur mechanism | Notes |
|---|---|---|
| Android 13+ | Real hardware blur (haze) | No caveats |
| Android 12/12L | Real blur, mask-based fallback path | Handled internally by haze, acceptable perf |
| Android <12 | Real blur (Skia path) or flat fallback if `isGlassmorphismEnabled=false` | haze's default policy applies; app's own toggle is the primary fallback trigger |
| Desktop JVM (Skiko) | Real blur (Skia-backed, haze's "optimal environment") | Confirmed via `:composeApp:run`, no exceptions |
| `isGlassmorphismEnabled = false` (any platform) | Flat translucent fill + `glow`-tinted highlight (alpha 0.06) | Documented fallback per work item |
| No `LocalHazeState` provided (e.g. isolated preview) | Same flat + glow fallback | Defensive null-check on `LocalHazeState.current` |

### Job B: Status-color tokens
- Added `statusOnline` (#4CAF50 light / #66BB6A dark) + `statusOffline` (#9E9E9E both) to `ExtendedColors`, exposed via `BulbousTheme.colors`.
- Swapped `BulbCard.kt:342` (offline signal-icon tint) and `ManageBulbsScreen.kt` `ManagedBulbCardContent` online/offline dot to the new tokens.
- Grep-confirmed 0 remaining `0xFF4CAF50`/`0xFF9E9E9E` in `ui/` outside the token definitions themselves and the deliberately out-of-scope `getSignalColor`/`getBulbColor`/`BulbControlScreen` bulb-color-when-off sites (different semantic, excluded per task constraint).

### Dependencies Added
- `dev.chrisbanes.haze:haze:1.7.2` (commonMain)
- `dev.chrisbanes.haze:haze-materials:1.7.2` (commonMain)

---

## Work Item: one-ui-control-components (merged with screen/component portion of shape-spacing-token-sweep)
- 61/61 jvmTest; both compiles green.
- BulbousSwitch/BulbousSlider(+gradient variant, BrightnessSliderControl)/SquircleIconBox created; 8 Switch + 3 brightness sliders + 1 temp slider + 4 CircleShape boxes swapped.
- Sweep (screens+components only, excl. OneUiDialog/App): all card shapes→BulbousShapes.card, pills→pill token, track grays + segmented-tab hex→tokens (grep-verified 0 remaining), OneUiSegmentedTabRow animated. Deprecated theme aliases deleted.
- Orchestrator grep confirms: 0 track grays, 0 stray SwitchDefaults, 0 dangling aliases. No reviewer agent (mechanical, compile+grep gate).
- Justified leave-behinds for item 4: status-dot semantic colors (no token yet — will add), dynamic bulb-color swatches (spec-excluded).

---

## Work Item: real-glassmorphism-dialogs
- 61/61 jvmTest; both compiles green; desktop app launches clean (haze on Skiko, no exceptions).
- Real backdrop blur via dev.chrisbanes.haze 1.7.2 (Android 13+ hw / 12 mask / desktop Skiko); hazeSource on App root, hazeEffect on OneUiDialog via LocalHazeState (crosses Dialog window boundary). Whole-app ambient wash REMOVED from App.kt (orchestrator-verified: no drawWithCache/radialGradient). isGlassmorphismEnabled now drives blur on/off (flat-translucent+glow fallback).
- 2 raw AlertDialog stragglers in ManageBulbsScreen migrated to OneUiDialog (orchestrator grep: 0 real raw dialogs remain).
- Folded item-4 residual: statusOnline/statusOffline tokens added to ExtendedColors; 2 status-dot sites swapped (orchestrator-verified consumed at BulbCard:343, ManageBulbsScreen:874-875). Remaining 0xFF9E9E9E/0xFF4CAF50 are getBulbColor/getSignalColor — different semantic, correctly out of scope.
- Light orchestrator review (read App.kt + grep) instead of reviewer agent: haze is a documented library, integration compiles + runs, visual correctness not headless-verifiable anyway.

## Work Item: shape-spacing-token-sweep (substantially completed across items 2-3 agents)
- Screen/component shapes+colors tokenized by components agent; dialogs+status by glassmorphism agent. Spacing.kt usage 0 -> 118. grep-verified: 0 track grays, 0 stray SwitchDefaults, 0 hardcoded RoundedCornerShape(dp) outside theme, 0 dangling aliases.
- RESIDUAL (honest): ~17 padding(Ndp) literals remain in screens (e.g. padding(20.dp)); remaining raw .dp are predominantly legit size/anatomy literals the spec keeps literal. Core intent met (Spacing = primary path). Residual = cheap future polish, NOT spawning a cold agent for 17 mechanical edits per efficiency directive.
- No reviewer agent (mechanical; compile+grep gate).
