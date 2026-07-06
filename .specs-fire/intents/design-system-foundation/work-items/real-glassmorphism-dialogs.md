---
id: real-glassmorphism-dialogs
title: Real frosted glassmorphism on dialogs, scoped correctly
intent: design-system-foundation
complexity: medium
mode: confirm
status: completed
depends_on:
  - amber-glow-theme-tokens
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-025
completed_at: 2026-07-06T11:06:24.697Z
---

# Work Item: Real frosted glassmorphism on dialogs, scoped correctly

## Description

Current "glassmorphism" is fake: `OneUiDialog.kt:29-33` paints flat semi-transparent color with no blur, while `App.kt:91-120` paints an ambient gradient wash behind the ENTIRE app — the exact inverse of the design spec rule ("glass only on dialogs and contextual menus, never on main content containers"). Implement real blur where feasible, correct fallback where not, and remove/rescope the app-wide wash.

## Acceptance Criteria

- [ ] `OneUiDialog` (rename `BulbousDialog`, keep old name as deprecated typealias until screens intent lands) uses REAL background blur where supported: Android 12+ via `Modifier.blur()` on a captured backdrop or `RenderEffect` approach; Desktop (Skia) via `Modifier.blur()` (supported by Compose Multiplatform on Skiko) — implementer must verify what CMP 1.11 supports for backdrop blur specifically; if true BACKDROP blur (blurring content behind a dialog window) is not achievable on a platform, fallback = current translucent fill + `glow` tinted radial highlight, documented in run log.
- [ ] Dialog surface: translucent surface color over blur (dark: #1C1C1C at ~80%, light: #F0EBF5 at ~75% — current alphas fine), border 1dp `chipBorder` token (replaces hardcoded 0x1FFFFFFF/0x14000000), radius = `dialog` shape token (24dp).
- [ ] `App.kt` whole-app ambient gradient (lines 91-120) REMOVED from behind main content. The `isGlassmorphismEnabled` setting now controls only dialog blur intensity (on = blur, off = flat translucent). If removal makes dark backgrounds feel flat, that is expected — screens intent reintroduces per-card glow deliberately per Calm+Glow design.
- [ ] Every dialog in the app inherits automatically (RenameDialog + all ManageBulbsScreen dialogs already wrap OneUiDialog — verify none bypass it; any AlertDialog stragglers migrated).
- [ ] Both platforms compile; dialogs legible over a busy scrolled list in light+dark (the fake-glass legibility bug); screenshots in run log.

## Technical Notes

Compose `Modifier.blur()` blurs the CONTENT it is applied to, not what's behind it — true backdrop blur needs the haze-style technique (render backdrop into a graphics layer, blur that layer under the dialog). Consider the `dev.chrisbanes.haze` library (KMP-ready, does exactly this) — allowed as a dependency if it works on both targets; else hand-roll for Android 12+ RenderEffect and accept translucent fallback on desktop/older Android. Keep the decision + platform matrix in the run log.

## Dependencies

- amber-glow-theme-tokens
