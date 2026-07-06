---
id: shape-spacing-token-sweep
title: Shape and spacing token enforcement sweep
intent: design-system-foundation
complexity: medium
mode: confirm
status: completed
depends_on:
  - amber-glow-theme-tokens
  - one-ui-control-components
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-025
completed_at: 2026-07-06T11:09:51.163Z
---

# Work Item: Shape and spacing token enforcement sweep

## Description

Mechanical but broad sweep: replace every hardcoded `RoundedCornerShape(Ndp)`, ad hoc `CircleShape`, and raw spacing `.dp` literal in ui/screens + ui/components with theme tokens (`BulbousShapes.card/pill/squircle`, `MaterialTheme.shapes.*`, `Spacing.*`). `Spacing.kt` currently has ZERO usages — this item makes tokens the only path.

## Acceptance Criteria

- [ ] All card shapes in BulbCard.kt (lines ~151, ~563), BulbListScreen.kt (GlobalControlsCard ~370-475, groups/bulbs cards), BulbControlScreen.kt, ManageBulbsScreen.kt, SettingsScreen.kt use the `card` token (20dp — note: value CHANGES from current 16dp, intentional per Calm mock).
- [ ] All pill-shaped elements (buttons, segmented tabs, FAB, search) use the `pill` token; remaining decorative `CircleShape` uses justified or converted to squircle.
- [ ] Padding/arrangement literals in ui/ replaced with `Spacing` tokens (map: 4→XS, 8→SM, 12→MD-ish, 16→MD/LG, 20/24→LG/XL per existing Spacing.kt definitions — implementer reads Spacing.kt first and extends it if a needed step is missing, rather than approximating). Icon SIZES and component-anatomy dims (switch 51×31 etc.) stay literal.
- [ ] Deprecated color/name aliases introduced by amber-glow-theme-tokens are deleted; no deprecation warnings remain.
- [ ] `OneUiSegmentedTabRow` (ManageBulbsScreen.kt:1563-1611) hardcoded container colors (0xFF2A2A2A / 0xFFEBEBEB) replaced with surfaceContainerHigh token; active-segment swap animated (`animateDpAsState`/`animateColorAsState`, ~150ms) per One UI slide-navigation pattern.
- [ ] grep proves no `RoundedCornerShape(` with a dp literal outside ui/theme + no `Color(0x` literals in ui/screens (excluding genuinely dynamic bulb-color math in BulbCard.getBulbColor).
- [ ] Both platforms compile; before/after screenshots of each screen in run log (light+dark).

## Technical Notes

Pure-mechanical item — good haiku candidate. Danger: blind regex replacement of `16.dp` — padding vs size vs offset must be judged per call site; sizes stay literal. Do file-by-file with compile checks between files.

## Dependencies

- amber-glow-theme-tokens
- one-ui-control-components
