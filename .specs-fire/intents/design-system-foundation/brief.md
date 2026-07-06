---
id: design-system-foundation
title: Calm+Glow Design System Foundation
status: completed
created: 2026-07-05T12:00:00Z
completed_at: 2026-07-06T11:10:08.189Z
---

# Intent: Calm+Glow Design System Foundation

## Goal

Replace the current One UI blue theme with the user-chosen hybrid of the Claude Design proposal: **Direction A "Calm"** (amber accent, flat layered surface cards, generous spacing) as the base visual language, plus **Direction B "Glow"** elements where specified (floating pill nav — separate intent; real frosted glass on dialogs). Establish complete, ENFORCED token systems (color, shape, spacing, typography, component styles) so screens stop hardcoding values.

## Users

End users get a coherent, intentional visual identity. Implementer agents get tokens instead of magic numbers.

## Problem

2026-07-05 gap analysis findings:
- Three conflicting design sources; code follows the blue spec doc while the approved direction is the amber Claude Design proposal.
- `Spacing.kt` tokens exist but are used NOWHERE — every screen hardcodes dp literals.
- No pill or squircle shape tokens; `CircleShape`/`RoundedCornerShape(16.dp)` hand-rolled at every call site.
- Slider/switch grays (`0xFF3A3A3A`, `0xFFC7C7CB`, `0xFF767577`) copy-pasted across 4+ files; 4 identical SwitchDefaults blocks in SettingsScreen alone.
- "Glassmorphism" is fake: flat translucent color, no blur (`OneUiDialog.kt:29-33`); ambient gradient wash incorrectly applied app-wide (`App.kt:91-120`) violating the design spec's own rule (glass only on dialogs/menus).
- Stock M3 Switch oversized (58×34 default) vs spec 51×31; no custom typeface loaded.

## Success Criteria

- `Theme.kt` implements the amber palette below, light + dark, via MaterialTheme colorScheme + an `ExtendedColors` local for non-M3 tokens.
- `Shapes.kt` exposes card/dialog/pill/squircle tokens; `Spacing.kt` tokens used by all screens (no raw dp literals for padding/gaps in ui/ after the sweep, excepting icon sizes).
- One `BulbousSwitch` and one `BulbousSlider` component; zero SwitchDefaults/track-color duplication.
- `OneUiDialog` renders REAL blur where the platform supports it, flat-translucent fallback elsewhere; app-wide gradient wash removed or scoped to dialogs.
- Hanken Grotesk (design proposal typeface, OFL licensed) bundled via composeResources and applied through Typography.

## Constraints

- Canonical token source: the table in `amber-glow-theme-tokens.md` (extracted from `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html`). The One UI spec doc remains authority for component ANATOMY (sizes, heights, switch dims); the purple LLM-reference doc is NOT authoritative for color.
- Runs THIRD, after architecture-detox (avoids merge collisions in screen files).
- Dark AND light themes must both be exercised in verification screenshots.

## Notes

Per-screen redesigns live in the separate `screen-redesign-calm-glow` intent, which depends on this one.
