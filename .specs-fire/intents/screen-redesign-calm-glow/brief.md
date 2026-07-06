---
id: screen-redesign-calm-glow
title: Screen Redesign — Calm Layout + Glow Navigation
status: completed
created: 2026-07-05T12:00:00Z
completed_at: 2026-07-06T22:40:57.659Z
---

# Intent: Screen Redesign — Calm Layout + Glow Navigation

## Goal

Apply the approved hybrid design (Calm flat-card layouts + Glow floating frosted pill navigation) to every screen, fix the concrete visual bugs captured in the 2026-06-29 screenshots, and complete Spanish localization so screens stop mixing languages.

## Users

End users. Current UI has reproducible layout bugs, illegible states, and a half-Spanish half-English interface.

## Problem

From 2026-07-05 gap analysis + screenshot audit:
- Manage screen: home-name text renders vertically one character per line ("M/y/Ho/m/e") — row overflow bug in `ManagedBulbCardContent`, 4 icon buttons crammed per row.
- Control screen: washed-out low-contrast power button; 36 unstyled FilterChips as the scene picker; inconsistent section rhythm.
- List screen: near-invisible collapsed app bar; selected-card highlight barely differs from white; off bulbs look identical to broken ones; slider tracks invisible in light mode.
- Onboarding/Scanning: zero redesign ever applied — stock M3 + raw monospace debug log as primary UI.
- No persistent navigation at all; mockups assume bottom nav.
- ~99 of 219 strings missing from values-es → mixed-language UI ("Groups" next to "Mis bombillas").

## Success Criteria

- Floating frosted pill bottom nav (Glow style) with Lights / Manage / Settings tabs; per-screen layouts follow Calm direction.
- All screenshot bugs fixed and verified by new screenshots (light+dark, ES+EN).
- Scene picker is a 2-3 column gradient tile grid.
- values-es complete; no hardcoded UI strings anywhere (grep-verified).
- ManageBulbsScreen split into maintainable files (<500 lines each).

## Constraints

- Depends on design-system-foundation (tokens/components) — runs FOURTH.
- Reference mocks: `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html` (Calm layouts, Glow nav pill), `docs/design/one_ui_design_spec.md` (component anatomy).
- Keep BulbViewModel API surface as stabilized by architecture-detox; screens adapt to it, not vice versa.
- Desktop (jvmMain window) must remain functional; bottom nav applies to compact width — desktop uses the same nav component docked appropriately (see design doc) or falls back to current top-level switching if rail work is deferred.

## Notes

`fix-manage-screen-overflow-split` is the highest user-pain item — schedule early in the run. Design doc exists for `floating-pill-navigation` (validate mode).
