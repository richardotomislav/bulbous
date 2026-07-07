---
id: compose-recomposition-sweep
title: Compose recomposition sweep — keyed items, stable models, remembered brushes
intent: codebase-optimization-sweep
complexity: medium
mode: confirm
status: completed
depends_on:
  - colorwheel-rasterization
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-028
completed_at: 2026-07-07T14:19:58.976Z
---

# Work Item: Compose recomposition sweep

## Description

Pattern cluster: non-keyed lazy content, unstable UI model, scroll-state reads too high, brushes rebuilt in animated/recomposed scopes.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `model/WizBulb.kt:11-32` | MED | UI model data class with `var` fields + `List<Int> cctRange` → inferred unstable; forces per-recomposition `equals()` over ~20 fields under strong skipping | `@Immutable` annotation; UI-facing fields to `val` (repo already copy-on-write) |
| `ui/screens/BulbListScreen.kt:325-356,275-312` | MED | Cards emitted via `forEachIndexed` inside single `item {}` — no keys, no contentType, virtualization defeated; `groupBulbs.chunked(2)` recomputed unremembered | Real `items(list, key = { it.mac })`; remember chunking |
| `ui/components/CollapsingHeader.kt:73-78` | MED | `collapseFraction` (changes every scroll frame) read at composable top for alpha + `lerp` color → whole header + `content()` recomposes per scroll frame | Defer to draw phase: `graphicsLayer { alpha }` / `drawBehind` |
| `App.kt:214-260` | MED | All 3 tabs stay composed (0-size hidden); hidden tabs re-run `collectAsState` + `remember(bulbs){sort/filter}` on every emission | Gate heavy derivations behind visibility, or move sort/filter to ViewModel |
| `ui/screens/BulbListScreen.kt:377-387` | MED | `remember(bulbs) { derivedStateOf { bulbs.filter... } }` — derivedStateOf observes nothing (plain param), pure indirection | Drop derivedStateOf; compute in `remember(bulbs)` |
| `ui/screens/control/PowerSection.kt:79`, `ui/components/BulbCard.kt:203-209` | MED | Glow `Brush.radialGradient` rebuilt every animation frame; `.alpha(glowAlpha)` reads animated float in composition → scope recomposes per frame during 400-500ms tween | `remember(glowColor)` brush; alpha via `graphicsLayer { }` |
| `ui/components/BulbousSlider.kt:136` | LOW | Gradient brush inline in `BulbousGradientSlider`, rebuilt per recomposition during drag | `remember(gradientStops)` |
| `ui/screens/control/ColorSection.kt:170-173` | LOW | Swatch `Brush.sweepGradient` reallocated per recomposition | Hoist/remember |
| `ui/components/SceneTileGrid.kt:112` | LOW | ~36 `SceneTile`s rebuild `Brush.linearGradient` when `currentSceneId` changes | `remember(style)` in tile |
| `ui/screens/ScanningScreen.kt:87-94` | LOW | Indeterminate `LinearProgressIndicator` animates forever, rendered even after `isDiscovering == false` | Compose only while discovering |
| `App.kt:106-108` | LOW | `viewModel.updateSettings(...)` called in composable body — side effect, can re-fire per recomposition | `LaunchedEffect(onboardingStep)` |
| `ui/components/BulbousSwitch.kt:33-40` | LOW | `SwitchDefaults.colors(...)` allocated per recomposition per switch | `remember(colors)` |
| `ui/screens/BulbListScreen.kt:5-7` | LOW | Dead infinite-transition imports | Delete |

Verified clean: Theme.kt typography, blur scoping (FloatingPillNav disables hazeEffect while animating), BrightnessSection/ModesSection/SquircleIconBox/SettingsScreen.

## Acceptance Criteria

- [ ] Bulb/group cards rendered via keyed `items()`; single-bulb update recomposes one card (verify with compiler reports or Layout Inspector)
- [ ] `WizBulb` stable (`@Immutable`, `val` fields) — no repo mutation regressions
- [ ] CollapsingHeader scroll no longer recomposes header content per frame
- [ ] All listed brushes/colors remembered; glow alpha via graphicsLayer
- [ ] derivedStateOf misuse, composition side effect, dead imports, scanning indicator fixed
- [ ] UI visually identical; existing tests pass

## Technical Notes

`WizBulb` `var`→`val` touches repository copy-on-write paths — mechanical but wide; do it first, compile-driven. Tab gating (App.kt:214) is a documented tradeoff — lightest fix is `if (visible)` around heavy `remember` derivations, keep composition for state preservation. Use compose compiler reports (wired in enable-release-minification) to confirm skippability before/after.

## Dependencies

- colorwheel-rasterization (same UI area; keep diffs separable)
