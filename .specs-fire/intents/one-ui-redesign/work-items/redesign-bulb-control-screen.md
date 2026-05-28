---
id: redesign-bulb-control-screen
title: Redesign Bulb Control Screen
intent: one-ui-redesign
complexity: high
mode: validate
status: pending
depends_on: [redesign-theme-foundations]
created: 2026-05-28T16:19:00Z
---

# Work Item: Redesign Bulb Control Screen

## Description

Refactor BulbControlScreen with a dynamic top app bar, elegant glowing center power button, thin sliders for brightness and temperature, and custom scene toggle cards.

## Acceptance Criteria

- [ ] Top App Bar collapses smoothly on scroll, transitioning the header icon and title details.
- [ ] Power button features a prominent circular design with a glowing drop-shadow when turned on.
- [ ] Brightness slider is thin (4dp height track) with an outer Accent Blue ring around the thumb.
- [ ] Temperature slider contains a horizontal gradient track (warm orange to cool blue) with visible snap dots.
- [ ] Night light and dim-to-warm cards are rounded at 16dp and styled as One UI setting toggles.
- [ ] Color picker wheel and control cards align with the design spec colors.

## Technical Notes

- Target file: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/BulbControlScreen.kt`
- Maintain 100K temperature clamping and haptic feedback triggers (ticks and clicks).

## Dependencies

- redesign-theme-foundations
