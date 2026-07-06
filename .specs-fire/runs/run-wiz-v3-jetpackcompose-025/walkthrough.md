---
run: run-wiz-v3-jetpackcompose-025
intent: design-system-foundation
generated: 2026-07-06
mode: batch (4 items, 2 agent sessions — efficiency-optimized)
---

# Walkthrough: Run 025 — Calm+Glow Design System Foundation

## Summary
Replaced the One UI blue theme with the approved amber Calm+Glow token system, built shared token-driven control components, swept screens/components free of hardcoded colors/shapes, and implemented REAL frosted-glass dialog blur (haze) — removing the incorrect whole-app ambient wash. Intent complete.

## Process note (efficiency)
Per user directive mid-run, collapsed 4 work items into 2 agent sessions to avoid re-reading shared screen files: item 2 (components) folded in item 4's screen/component sweep; item 3 (glassmorphism) folded in item 4's status-token residual. Mechanical items verified by orchestrator grep+compile (no reviewer agents); only the haze integration got a (light) review.

## Key changes
- **Theme**: amber primary (#FF8A00/#FF9D2E), ExtendedColors CompositionLocal (ink/track/switch/chip/accentWeak/glow/status tokens), TemperatureGradientStops, card/dialog/pill/squircle shapes, Hanken Grotesk (instanced from upstream variable font).
- **Components**: BulbousSwitch (51x31), BulbousSlider (+gradient variant, shared BrightnessSliderControl), SquircleIconBox — replace 8 switches, 4 sliders, 4 CircleShape boxes.
- **Sweep**: Spacing usage 0→118; zero hardcoded track grays / SwitchDefaults / RoundedCornerShape(dp) / dangling aliases (grep-verified). Residual: ~17 padding literals (honest polish debt).
- **Glassmorphism**: dev.chrisbanes.haze 1.7.2 real backdrop blur (Android + desktop Skiko), hazeSource on root / hazeEffect on OneUiDialog via LocalHazeState; app-wide gradient wash REMOVED; 2 AlertDialog stragglers migrated.

## Gates
61/61 jvmTest, compileDebugKotlin + compileKotlinJvm green, desktop app launches clean.

## Deferred / debt
- Visual light+dark screenshot verification: needs the screen-redesign run (no preview surface yet).
- ~17 padding(Ndp) literals uncconverted (cheap future polish).
- `object BulbousTheme` vs `@Composable fun BulbousTheme` naming (unusual but legal).

## Dependencies added
haze + haze-materials 1.7.2 (commonMain).
