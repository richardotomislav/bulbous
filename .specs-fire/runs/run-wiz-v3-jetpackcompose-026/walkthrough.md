# Walkthrough: Run 026 — Screen Redesign (Calm Layout + Glow Nav)

**Intent:** screen-redesign-calm-glow · **Scope:** batch, 8 work items · **Completed:** 2026-07-06

All 8 items landed. Both compile targets (`compileKotlinJvm`, `compileDebugKotlin`) green after every group; full `jvmTest` suite green at run end. Reviewer-agent passes on the four high-structural-risk items (nav, list, control+scenes, manage-split); compile+grep gates on the rest.

## What changed, by item

### 1. floating-pill-navigation (validate)
New `ui/components/FloatingPillNav.kt` — frosted 3-tab pill floating 16dp above the bottom edge, `accentWeak` active pill, hide-on-scroll via `NestedScrollConnection` (offset + alpha). `App.kt` restructured around an always-composed `TabHost` (hidden tabs clipped to 0dp, not disposed) because `rememberSaveable` doesn't resolve in this KMP commonMain. `BulbControlScreen` became a detail push over the Lights tab (pill hidden). New screen contract: `bottomContentPadding: Dp` + `pillNavConnection: NestedScrollConnection?` on all 3 tab screens. Back chain: detail → list → default tab → exit.

### 2. redesign-bulb-list-calm (confirm)
New shared `ui/components/CollapsingHeader.kt` (pinned bar + fading large title; `forceCollapsed` guard added after review for empty/placeholder states — detached LazyListState otherwise left orphan action icons). `BulbCard.kt` rewritten: three distinct states (default / ON with accentWeak fill + glow behind the squircle icon / pressed), explicit OFF (ink3) vs OFFLINE (statusOffline dot) vs loading (progress ring). Global controls moved to `surface` so slider inactive tracks are visible in light theme. Flat pill extended-FAB rides above the nav.

### 3+4. scene-tile-grid + redesign-bulb-control-calm (merged, same file)
`BulbControlScreen.kt` decomposed 878→357 lines with sections extracted to `ui/screens/control/{PowerSection,BrightnessSection,ColorSection,ModesSection}.kt`. 36 scene FilterChips replaced by `ui/components/SceneTileGrid.kt` — 3-column gradient tiles grouped by category (Whites / Moods / Colors & Party / Seasonal / Functional), styles in a `SceneStyle` table beside the scene defs in `model/WizMessages.kt` (sanctioned color-literal exemption). Power button uses primary fill + `glow` when ON; temperature slider consumes `TemperatureGradientStops`; color section = 6 preset swatches + conic "more colors" swatch opening `ColorWheel` in a glass dialog. Behavior parity verified against the HEAD version (rename, forget, offline warning, kebab, min-brightness clamps).

### 5. fix-manage-screen-overflow-split (confirm)
The reproducible vertical-text overflow bug is gone: All-Bulbs rows now render through generic `ui/components/EntityCard.kt` — a two-line text block (`weight(1f)`, `maxLines=1`, Ellipsis) + status dot + a single kebab `DropdownMenu` (edit / hide / move / delete moved into the menu), replacing the unweighted Row that crammed IP + home icon + home name + 4×36dp buttons. `ManageBulbsScreen.kt` split 1611→257 lines (scaffold + tabs only) with `manage/{HomesSection,GroupsSection,BulbsSection,ManageDialogs}.kt`; the three near-identical card implementations unified into `EntityCard`. `HomeDialog` enforces a 24-char name limit. `OneUiSegmentedTabRow` promoted to `ui/components/`. The 2026-05-23 duplicate-LazyColumn-key crash fix (physicalBulbs filtering of virtual group members) survives, commented, in ManageBulbsScreen.kt.

### 6. redesign-settings-calm (autopilot)
`SettingsScreen.kt`: `LargeTopAppBar` → shared `CollapsingHeader` + LazyColumn. Rows grouped into Calm cards (Appearance / About) with `ink2` section labels; existing 56/72dp row anatomy and `BulbousSwitch` usage preserved. The misleading "Glassmorphism" toggle is now "Frosted dialogs" / "Diálogos esmerilados" (describes the actual behavior: dialog background blur). Theme selection kept as toggle rows — current model is dark + follow-system booleans, not a 3-way choice.

### 7. redesign-onboarding-scanning-calm (confirm)
`OnboardingScreen.kt`: centered `SquircleIconBox` app icon with a radial `glow` halo, ink2 subtitle, pill CTA. `ScanningScreen.kt`: fixed header (title, current-IP indicator, primary `LinearProgressIndicator`) over a scrolling region of Calm bulb cards that animate in as found — layout no longer jumps as the list grows. The raw monospace debug log is out of the primary UI, behind a collapsed "Show details" / "Mostrar detalles" toggle. All callbacks and the onboarding→scanning→main flow untouched.

### 8. complete-spanish-localization (autopilot, last)
79 missing keys translated in `values-es/strings.xml` — EN/ES now at scripted-diff parity (0 missing, 0 dupes; placeholders preserved; consistent bombilla/hogar vocabulary). androidMain res was already mirrored. Hardcoded-literal sweep found exactly one offender: `FloatingPillNav.kt` default English tab labels — defaults removed, labels now required params (App.kt already supplied localized strings).

## Key decisions

- **Always-composed TabHost** instead of `rememberSaveable` (unresolvable in commonMain) — imposes the run-wide constraint that tab screens must not run side effects while hidden; verified for all three.
- **Sequential single-owner agents** per screen group (token-efficiency over wall-clock) to avoid strings.xml / CollapsingHeader races; localization scheduled last to catch strings added by earlier items.
- **EntityCard generic** collapses three ~140-line card duplicates into one component.

## Standing gaps (deferred, not regressions)

- **Runtime visual verification / screenshots** (light+dark, EN+ES) — no device/emulator available this run; every item is compile-verified only. Manual smoke of manage CRUD + hide-on-scroll + tab switching recommended on next device session.
- Desktop nav-rail variant (pill reused on desktop for now).
- ~17 residual `padding(Ndp)` literals from Run 025 (cheap future polish).

## Artifacts

- Plan: `plan.md` · Tests: `test-report.md` · Reviews: `review-report.md` · Log: `run.md`
