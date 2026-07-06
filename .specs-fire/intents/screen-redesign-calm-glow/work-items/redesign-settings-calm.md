---
id: redesign-settings-calm
title: Redesign Settings screen (Calm)
intent: screen-redesign-calm-glow
complexity: low
mode: autopilot
status: completed
depends_on:
  - floating-pill-navigation
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T22:25:28.188Z
---

# Work Item: Redesign Settings screen (Calm)

## Description

SettingsScreen.kt (266 lines) is closest to compliant already (row heights match spec). Align it with the Calm direction: collapsing header, grouped cards, shared components, and re-labeled glassmorphism setting.

## Acceptance Criteria

- [ ] `LargeTopAppBar` replaced with shared CollapsingHeader component (from list/control redesign items).
- [ ] Settings rows grouped into Calm cards by category (Appearance / Behavior / About-ish) with `card` radius and section labels in `ink2`; row heights keep 56/72dp anatomy (already correct — preserve).
- [ ] All switches confirmed BulbousSwitch (should already hold post one-ui-control-components; verify zero SwitchDefaults here).
- [ ] "Glassmorphism" toggle renamed/redescribed to match its actual new behavior (dialog frosted blur on/off), localized in EN+ES.
- [ ] Theme toggle (dark/light/system) presented per Calm mock pattern (segmented control via shared OneUiSegmentedTabRow, or existing pattern if mock shows rows — implementer checks mock's Settings screen and follows it).
- [ ] Bottom padding accounts for floating pill nav; both platforms compile; screenshots light+dark.

## Technical Notes

Low complexity — mostly consuming components built earlier. Good haiku candidate.

## Dependencies

- floating-pill-navigation
