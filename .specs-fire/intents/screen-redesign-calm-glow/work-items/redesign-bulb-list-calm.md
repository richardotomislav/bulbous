---
id: redesign-bulb-list-calm
title: Redesign Bulb List screen (Calm)
intent: screen-redesign-calm-glow
complexity: medium
mode: confirm
status: completed
depends_on:
  - floating-pill-navigation
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T12:51:04.423Z
---

# Work Item: Redesign Bulb List screen (Calm)

## Description

Apply Calm direction to BulbListScreen.kt (543 lines) fixing the screenshot bugs: invisible collapsed app bar, indistinguishable card highlight states, off-vs-broken bulb ambiguity, invisible slider tracks, inconsistent FAB elevation.

## Acceptance Criteria

- [ ] Header: replace `MediumTopAppBar` with the Calm mock's header pattern — large "My Home ▾" title + "N/M bulbs active" subtitle as list content that collapses into a compact pinned bar (title + refresh/overflow) on scroll; never renders as floating orphan icons over blank space (screenshot 1 bug).
- [ ] Card states, exactly three, visually distinct in light AND dark: default (surface), bulb-ON (surface + `accentWeak` wash + colored SquircleIconBox glow via `glow` token), pressed/selected (surfaceContainerHigh). Current pale-lavender selected tint replaced.
- [ ] OFF bulbs: icon at full structure with `ink3` tint + explicit "Off" status text — clearly different from OFFLINE bulbs (statusdot red/gray + "Offline"/"Sin conexión"). Loading state distinct (progress ring on icon box).
- [ ] Sliders/switches already shared components — verify GlobalControlsCard uses BulbousSlider/BulbousSwitch; inactive track must be visible against card surface in light mode (the `trackInactive` #D7D7DE token, screenshot 1 bug).
- [ ] FAB replaced with Calm mock pattern: pill extended-FAB ("+ Add" / localized) in `primary`, flat (no heavy shadow), sits above the floating nav (offset accounts for pill nav height).
- [ ] Group rows and bulb rows unified rhythm: same height/padding tokens as spec §2.12 grouped-card pattern (that part was already close — preserve).
- [ ] Both platforms compile; screenshots light+dark ES+EN in run log.

## Technical Notes

Per-bulb glow (Direction B element) intentionally allowed on ON-state cards only — subtle, `glow` token radial behind icon box, not the whole card. Depends on floating-pill-navigation for scaffold/content-padding integration.

## Dependencies

- floating-pill-navigation
