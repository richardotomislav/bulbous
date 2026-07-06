---
id: floating-pill-navigation
title: Floating frosted pill bottom navigation
intent: screen-redesign-calm-glow
complexity: high
mode: validate
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T12:13:13.097Z
---

# Work Item: Floating frosted pill bottom navigation

## Description

Add the Glow-direction floating pill navigation bar and restructure `App.kt`'s full-screen `AnimatedContent` state machine into tab-based navigation with Lights / Manage / Settings destinations. This is the largest structural UI change — see design doc `floating-pill-navigation-design.md`.

## Acceptance Criteria

- [ ] New `ui/components/FloatingPillNav.kt`: frosted pill (blur via the glassmorphism mechanism from real-glassmorphism-dialogs, translucent fallback), 3 items (Lights, Manage, Settings) with icon + label, active item = `accentWeak` background pill + `primary` icon tint, floats 16dp above bottom edge, hides on scroll-down / reveals on scroll-up (nested scroll connection).
- [ ] `App.kt` restructured: top-level `Scaffold` hosts the nav; tab switch preserves each tab's state (`rememberSaveable`/movableContentOf or manual state hoisting); BulbControlScreen remains a DETAIL push over the Lights tab (nav hides on detail screens); onboarding/scanning flow remains pre-nav (no pill until onboarding complete).
- [ ] Back handling: Android back from detail → list; back on root tab → default tab → exit. Desktop window: same nav component rendered; AppBackHandler behavior unchanged.
- [ ] Content bottom padding accounts for the floating pill (no content hidden behind it; LazyColumn contentPadding).
- [ ] All existing screen entry points reachable; no navigation dead ends; both platforms compile; screen-recording or screenshots of tab switching in run log.

## Technical Notes

Do NOT add a navigation library — the app has 6 destinations; the existing sealed-state approach is fine, just reorganized into (tab, detailStack) shape. Manage tab = ManageBulbsScreen (it already contains Add flow via segmented tabs). Scenes tab from the mock DROPPED deliberately (scenes are per-bulb in this app, not global) — decision recorded in design doc.

## Dependencies

(cross-intent: design-system-foundation complete — tokens, components, glass mechanism)
