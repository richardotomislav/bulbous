---
id: amber-glow-theme-tokens
title: Amber Calm+Glow theme tokens (color, shape, type)
intent: design-system-foundation
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-025
completed_at: 2026-07-06T10:22:14.510Z
---

# Work Item: Amber Calm+Glow theme tokens (color, shape, type)

## Description

Rebuild `ui/theme/` around the approved amber palette from the Claude Design proposal. Add an `ExtendedColors` composition local for tokens M3's colorScheme can't express (track, switchOff, glow, weak, chip, sep). Add pill + squircle shapes. Bundle Hanken Grotesk.

## Acceptance Criteria

- [ ] `Theme.kt` colorScheme values — LIGHT: background #F2F2F7, surface #FFFFFF, surfaceContainer #F4F4F8, surfaceContainerHigh #E8E8EF, onBackground/onSurface #0B0B0C, primary #FF8A00, secondary #FFB24A, onPrimary #FFFFFF, outline alpha-black 7% (0x12000000). DARK: background #0D0D0D, surface #1C1C1C, surfaceContainer #242424, surfaceContainerHigh #2C2C2C, onBackground/onSurface #FFFFFF, primary #FF9D2E, secondary #FFB24A, onPrimary #1A1206, outline alpha-white 8% (0x14FFFFFF).
- [ ] `ExtendedColors` CompositionLocal with light/dark pairs: `ink2` (50% black / 58% white), `ink3` (34% black / 38% white), `trackInactive` (#D7D7DE / #3A3A3A), `switchOff` (#C7C7CB / #5A5A5E), `chip` (#FFFFFF / #2A2A2A), `chipBorder` (12% black / 14% white), `accentWeak` (rgba(255,138,0,0.12) / rgba(255,157,46,0.16)), `glow` (rgba(255,138,0,0.18) / rgba(255,157,46,0.30)). Exposed as `BulbousTheme.colors` accessor.
- [ ] Temperature slider gradient stops defined ONCE here: #FF8A3D, #FFCC80, #FFF6D8, #E1F2FF, #7FC8FF (consumed later by control components).
- [ ] `Shapes.kt`: `card = RoundedCornerShape(20.dp)`, `dialog = RoundedCornerShape(24.dp)`, `pill = RoundedCornerShape(50)` (percent), `squircle = RoundedCornerShape(31%)` helper for icon containers (mock uses 13-16dp radius on 42-52dp boxes ≈ 31%). Mapped into MaterialTheme.shapes where sensible (medium=card, extraLarge=dialog) plus a `BulbousShapes` accessor for pill/squircle.
- [ ] Hanken Grotesk (weights 400, 500, 600, 700, 800 — download OFL TTFs from Google Fonts) added under `composeApp/src/commonMain/composeResources/font/`; `Typography` in Theme.kt keeps the existing One UI type SCALE (sizes/weights already correct per gap analysis) but sets fontFamily to Hanken Grotesk throughout.
- [ ] App compiles + runs on both platforms in light and dark; screenshot each theme attached to run log.
- [ ] No screen-level changes in this item beyond what compiles (screens still reference old names → provide deprecated aliases if needed to keep this item small).

## Technical Notes

Token source of truth: `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html` `<script data-dc-script>` CSS variables (verify values there before implementing — listed above from 2026-07-05 extraction). Existing color names (OneUiAccentBlue etc.) will be dangling: rename to Bulbous*/palette-neutral names, keep a thin alias layer if it shrinks the diff; the shape/spacing sweep item deletes aliases. ThemeViewModel dark/light/system logic unchanged.

## Dependencies

(none)
