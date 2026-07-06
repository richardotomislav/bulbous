---
run: run-wiz-v3-jetpackcompose-026
intent: screen-redesign-calm-glow
scope: batch (8 items)
mode: mixed (validate ×1, confirm ×5, autopilot ×2)
strategy: orchestrator + Sonnet implementer agents; batch by shared files; reviewer pass per high-risk screen; localization last
revised_at: 2026-07-06
---

# Implementation Plan: Run 026 — Screen Redesign (Calm Layout + Glow Nav)

Revised mid-run after item 1 (nav) landed. Records the discoveries that constrain every
remaining item, the efficiency-driven batching, and the execution order.

## Status

| # | Item | Mode | State | Agent group |
|---|------|------|-------|-------------|
| 1 | floating-pill-navigation | validate | **implemented + reviewed**, pending final recompile | (done) A |
| 2 | redesign-bulb-list-calm | confirm | pending | B — creates CollapsingHeader |
| 3 | scene-tile-grid | confirm | pending | C — merged w/ item 4 |
| 4 | redesign-bulb-control-calm | confirm | pending | C — merged w/ item 3 |
| 5 | fix-manage-screen-overflow-split | confirm | pending | D |
| 6 | redesign-settings-calm | autopilot | pending | E |
| 7 | redesign-onboarding-scanning-calm | confirm | pending | F |
| 8 | complete-spanish-localization | autopilot | pending | G — last |

## Run-026 Hard Constraints (discovered building nav — EVERY screen agent must honor)

1. **No `rememberSaveable` in commonMain** — this KMP module fails to resolve it ("Unresolved
   reference"). Use plain `remember` + state hoisted into the caller. Nav preserves per-tab
   state via an always-composed `TabHost` (hidden tabs clipped to 0dp, not disposed).
2. **All 3 tab screens are ALWAYS composed** (TabHost). No `LaunchedEffect` / side-effect that
   triggers network, discovery, or state resets on composition or while hidden. Cheap StateFlow
   collection is fine; expensive continuous work is not. (Verified current Manage/Settings have
   zero such effects — keep it that way.)
3. **Screen signature contract from nav** — `BulbListScreen`, `ManageBulbsScreen`,
   `SettingsScreen` now take `bottomContentPadding: Dp` + `pillNavConnection: NestedScrollConnection?`.
   Preserve both; apply `bottomContentPadding` to the scroll container's `contentPadding`
   (not an unused param) and chain `pillNavConnection` via `.nestedScroll(...)`.
4. **Tokens only** — use `BulbousTheme.colors.{glassFill,accentWeak,glow,ink2,ink3,chipBorder,
   statusOnline,statusOffline}`, `BulbousShapes.*`, `Spacing.*`, `TemperatureGradientStops`.
   The Run 025 sweep + this run's `glassFill` dedup mean NO new `Color(0x…)` or
   `RoundedCornerShape(Ndp)`/raw shape `.dp` outside `ui/theme` (padding `.dp` is fine).
5. **`CollapsingHeader.kt`** — a NEW shared component. **list-calm (group B) creates it**;
   control-calm (C) and settings-calm (E) CONSUME it. Therefore B runs before C and E.
6. **Detail push** — `BulbControlScreen` is a detail over the Lights tab; pill hidden there. It
   is NOT always-composed (rendered via AnimatedContent only when `selectedBulb != null`), so its
   own `LaunchedEffect`s are unaffected by constraint #2.
7. **Gate command** (both targets must reach BUILD SUCCESSFUL):
   `$env:JAVA_HOME="%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"; .\gradlew.bat :composeApp:compileKotlinJvm :composeApp:compileDebugKotlin --console=plain`
   Orchestrator runs `:composeApp:jvmTest` (61 green) once at run end — screens are UI-only, tests
   unaffected per item.

## Execution Order & Batching (efficiency-driven)

Shared-file topology forces order; wall-clock is deprioritized vs. token/context cost, so screen
agents run **sequentially, one owning its files** (avoids strings.xml / CollapsingHeader races).

- **A. nav** — DONE. FloatingPillNav.kt + App.kt TabHost + 3-screen contract + back chain. Reviewed.
- **B. list-calm** (Sonnet) → **creates `ui/components/CollapsingHeader.kt`**. Files: BulbListScreen.kt,
  BulbCard.kt, +CollapsingHeader.kt. Fixes: collapsing header vs orphan icons, 3 distinct card
  states (default / ON+accentWeak+glow / pressed), OFF-vs-OFFLINE clarity, visible inactive track,
  flat pill extended-FAB above nav. → **cavecrew-reviewer** pass → gate.
- **C. control + scene-grid MERGED** (Sonnet, items 3+4 same file) → consumes CollapsingHeader,
  creates `ui/components/SceneTileGrid.kt` + `SceneStyle` map beside scene defs (BulbousConstants.kt),
  extracts `ui/screens/control/` sections. Fixes: token power button, unified section rhythm,
  gradient temp slider, swatch-row color section + wheel-in-dialog, modes switches. → **cavecrew-reviewer** → gate.
- **D. manage overflow-split** (Sonnet) → ManageBulbsScreen.kt → `manage/{HomesSection,GroupsSection,
  BulbsSection,ManageDialogs}.kt`; unify to generic `EntityCard`; move `OneUiSegmentedTabRow` to
  `ui/components/`; fix vertical-text overflow (weighted two-line + kebab menu); HomeDialog maxLength 24.
  Preserve duplicate-key crash fix. → **cavecrew-reviewer** (structural/risky) → gate.
- **E. settings-calm** (Sonnet, autopilot) → SettingsScreen.kt, consumes CollapsingHeader, grouped
  cards, glassmorphism-label rename, theme segmented control. → compile + grep gate (no reviewer agent).
- **F. onboarding-calm** (Sonnet) → OnboardingScreen.kt + ScanningScreen.kt (pre-nav, no pill dep):
  glow squircle icon, pill CTA, discovered-bulb list card, demote raw monospace log to a details
  toggle. → light gate; optional cavecrew-reviewer only if diff is large.
- **G. spanish-localization** (Sonnet, autopilot, LAST) → complete values-es to match values (~219
  vs ~120), mirror androidMain strings, grep-sweep hardcoded literals introduced by B–F. → compile
  + scripted EN/ES key-diff gate.

## Review policy (lean, per efficiency directive)

- Reviewer agent (cavecrew-reviewer, terse) only for B, C, D (highest structural risk).
- E, G (autopilot) + F (light) → orchestrator compile + grep verification, no agent.
- One gate per group; `jvmTest` once at run end.
- Auto-commit: after group A (keystone checkpoint) and once at run completion (per user policy).

## Deferred / out of scope (tracked, not this run)

- Runtime visual verification of hide-on-scroll + tab-switch (no device/emulator this pass;
  compile-verified only). Flag in walkthrough as the standing screenshot gap.
- Desktop nav-rail variant (pill reused on desktop; rail = future item).
- ~17 residual `padding(Ndp)` literals from Run 025 (cheap future polish).
