---
id: redesign-bulb-control-calm
title: Redesign Bulb Control screen (Calm)
intent: screen-redesign-calm-glow
complexity: medium
mode: confirm
status: completed
depends_on:
  - scene-tile-grid
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T18:24:14.781Z
---

# Work Item: Redesign Bulb Control screen (Calm)

## Description

Apply Calm direction to BulbControlScreen.kt (967 lines): fix the washed-out power button, unify section rhythm, wire the temperature gradient to theme tokens, restructure the color picker per mock (swatch row + wheel as secondary), and integrate the scene tile grid.

## Acceptance Criteria

- [ ] Power button: large tappable circle, ON = solid `primary` fill with `onPrimary` glyph + `glow`-token outer radial (replaces the barely-visible pale-yellow blur, screenshot 2 bug); OFF = `surfaceContainerHigh` fill + `ink2` glyph. Contrast verified in light+dark. Existing shadow-based glow (lines ~305-359) replaced by token-driven treatment.
- [ ] Section cards (Brightness, Color, Scenes, Modes) share ONE internal padding/typography rhythm: same header row pattern (ink2 label, no multicolor emoji-style icons), same `card` radius, same Spacing tokens — kills the inconsistent vertical rhythm from screenshot 2.
- [ ] Temperature control uses the BulbousSlider gradient variant with theme gradient stops (#FF8A3D→#7FC8FF); "3600K" value label in `primary` (replaces the clashing cyan), Warm/Cold captions in `ink3`, localized.
- [ ] Color section per Calm mock: horizontal row of 6 preset swatch circles + 1 "more colors" conic-gradient swatch opening the existing ColorWheel in a glass dialog (wheel demoted to secondary entry, not removed).
- [ ] Scene section embeds `SceneTileGrid` (from scene-tile-grid item).
- [ ] Modes section (Night Light, Dim to Warm): BulbousSwitch, consistent SquircleIconBox leading icons, localized subtitles both locales (screenshot 2 showed EN subtitles under ES title).
- [ ] `LargeTopAppBar` replaced with same collapsing header pattern as bulb list (bulb name + K/status subtitle); shared brightness slider component confirmed in use.
- [ ] Both platforms compile; screenshots light+dark ES+EN.

## Technical Notes

File is 967 lines pre-split; extract sections into `ui/screens/control/` files (PowerSection, BrightnessSection, ColorSection, ModesSection) while touching them — target <400 lines for the screen scaffold. Depends on scene-tile-grid (embeds it); shares collapsing-header component with redesign-bulb-list-calm — whichever runs first creates `ui/components/CollapsingHeader.kt`, the other consumes it.

## Dependencies

- scene-tile-grid
