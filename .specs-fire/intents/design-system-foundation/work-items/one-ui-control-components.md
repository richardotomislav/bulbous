---
id: one-ui-control-components
title: Shared BulbousSwitch, BulbousSlider, squircle icon container
intent: design-system-foundation
complexity: medium
mode: confirm
status: completed
depends_on:
  - amber-glow-theme-tokens
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-025
completed_at: 2026-07-06T10:47:41.811Z
---

# Work Item: Shared BulbousSwitch, BulbousSlider, squircle icon container

## Description

Kill the duplicated control styling: 4 identical SwitchDefaults blocks in SettingsScreen, hardcoded track grays in 4+ files, two different slider track heights, near-identical brightness sliders in BulbCard vs BulbControlScreen. Build three shared components consumed everywhere.

## Acceptance Criteria

- [ ] `ui/components/BulbousSwitch.kt`: 51×31dp track, 27dp thumb (One UI spec §2.13 anatomy), colors exclusively from theme/ExtendedColors (`primary` checked, `switchOff` unchecked). Replaces ALL `Switch(...)` call sites: SettingsScreen.kt:96-169 (×4), BulbListScreen.kt:419 (GlobalControlsCard), BulbControlScreen.kt:477-495 + 532-550 (Night Light / Dim to Warm). Zero `SwitchDefaults.colors` outside this file afterward.
- [ ] `ui/components/BulbousSlider.kt`: single track height 5dp, pill track, ringed circular thumb per design mock; active=primary, inactive=`trackInactive` token; optional gradient-track variant taking the temperature gradient stops from theme. Haptics: absorb the existing `HapticControlSlider` logic (BulbControlScreen.kt) so haptic behavior is identical.
- [ ] Shared `BrightnessSliderControl(value, onChange, modifier)` built on BulbousSlider, used by BOTH `BulbCard.kt` (line ~518 slider) and `BulbControlScreen.kt` BrightnessControlCard — deletes the duplicate implementations.
- [ ] `ui/components/SquircleIconBox.kt`: squircle-shaped (theme token) icon container, sizes 42/48/52dp; replaces `CircleShape` containers at BulbCard.kt:218, BulbListScreen.kt EmptyState (~line 498), ManageBulbsScreen.kt GroupIconOption (~line 1260).
- [ ] grep proves zero occurrences of `0xFF3A3A3A`, `0xFFC7C7CB`, `0xFF767577`, `0xFFD7D7DE` in ui/screens + ui/components outside theme files.
- [ ] Both platforms compile; sliders still emit haptics on Android; visual smoke in light+dark.

## Technical Notes

Slider: keep using M3 `Slider` with custom `thumb`/`track` composable lambdas rather than full custom gesture handling — preserves accessibility + existing InteractionSource snap-back fix. The temperature slider in BulbControlScreen currently draws its own 12dp gradient bar (lines ~738-745) with a hardcoded 5-stop list DIFFERENT from the mock's — the gradient-track variant replaces it using theme stops.

## Dependencies

- amber-glow-theme-tokens
