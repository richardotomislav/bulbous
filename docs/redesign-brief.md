# Bulbous redesign — grill brief (2026-10-14)

Status: shared understanding confirmed 2026-10-14; prototype folded back (findings below). Feeds `/to-spec`.
Sources: grill rounds 1-4, ADB research of the official app, `docs/adr/0001`, `docs/GLOSSARY.md`.

## Destination

Bulbous = the fastest, cleanest way to control WiZ bulbs on your LAN: zero account, zero
Bluetooth, instant and tactile, never lies about state, never loses your data.

**In scope**: discovery/add, Homes, Rooms, bulbs, power/brightness, Modos de luz, Color,
Effects, captured Scenes, quick actions, platform surfaces (tile, device controls, widget, tray).

**Edge bets** (all local): zero-account onboarding; sub-100ms tactility; multi-select bulk
control; local effects engine; no-cloud backup/restore.

**Out**: schedules/rhythm authoring, cloud, Matter/HA, accounts, sync features
(SpaceSense/TV/music), event history (Cronologia).

## Design

Full M3 Expressive (ADR-0001): `MaterialExpressiveTheme`, expressive `MotionScheme` as default,
morphing transitions (card -> control hero), spring physics, haptics on primary interactions;
reduced-motion still honored. No version pins — latest including alphas (material3 was
`1.13.0-alpha02` at decision time).

## IA — 2 tabs + center action

- **Luces** (root): header (home switcher, Manage entry); Rooms section (cards with master
  toggle + aggregate brightness bar); Bulbs section (inline gradient brightness bars, official
  app-inspired); long-press -> multi-select -> bulk bar (on/off, brightness, color, capture
  Scene, assign Room). Error surface lives at app root — never inside a tab.
- **Center (W)**: quick-actions sheet — all on / all off, saved quick actions (incl. Scenes), add.
- **Ajustes**: appearance/theme, language, backup/restore (JSON), log export, hidden bulbs,
  "Permitir local" help (the official app's UDP toggle), about.
- **Pushed**: Control (Room | Bulb | multi-selection) — hero glow state, power orb, brightness,
  Modos de luz, Color (CCT + wheel + presets), Effects, Scenes (apply + capture); Manage —
  Homes CRUD, Rooms CRUD (membership), Bulbs (add via LAN discovery + manual IP, rename, assign
  Room, hide/forget, reorder), Scenes management (list/rename/delete).
- One dialog host; sheets for quick actions; real routes (kills the dead Add path, stacked
  dialogs and per-tab snackbar classes of bug).

## Domain

`docs/GLOSSARY.md` governs. Home (network location) -> Bulbs; **Room** = multi-bulb entity, one Room
per Bulb (official model); **Light mode** = one-tap preset; **Scene** = Room/Bulb-scoped captured
snapshot; **Effect** = phone-driven UDP animation; **Quick action**; **Hidden bulb**. The word
"group" dies everywhere.

## Order (pre-rebuild)

1. Restore CI (GitHub Actions: compile + jvmTest) — green.
2. Toolchain/dependency upgrade, no pins.
3. Pre-phase fixes: Intent 6 Phase 1 persistence cluster; single `BulbRepository` + settings
   races; mock-wiz id-echo; codec JsonNull.
4. UI rebuild — flow-first, delete-wins, on the new seams.

Quality bar: publish-grade — complete EN+ES, no silently dropped errors, a11y as its own ticket.

## Known-issues classification (confirmed in round 4)

- **Dies in the rebuild**: dead Add path, invisible errors, stacked RenameDialogs, dialog theme
  mismatch, chrome inconsistencies, duplicated nav affordances, scan-label bug, reset-scope bug,
  contrast picks, color-wheel throttle + dead param, scene-tile leftovers.
- **Rides as a requirement** (must not regress): streaming throttle on color/effects,
  both-theme contrast pass, tile legibility, i18n completion, global error surfacing, a11y.
- **Pre-phase**: persistence cluster, single-repo + settings races, mock-wiz, codec JsonNull.
- **Already fixed** (verify only): scene chips, home-name wrap.

## Prototype findings (done 2026-10-14)

Built and launch-verified: branch `prototype/nav-m3e` @ `641fa4e` (throwaway mini-project at
`prototype/`; run `gradlew.bat --project-dir prototype run` with JAVA_HOME = Android Studio JBR
from that worktree). Full report `prototype/REPORT.md`; screenshots `prototype/screenshots/`.
The prototype worktree and its report were deleted with the 2026-11-23 compaction; the branch
`prototype/nav-m3e` is still in the repo (`git worktree add` it to get the code back), and its
findings below are what the shipped shell was built from.

Answers to the four questions:

1. **Flow: yes, with reservations.** 2 tabs + center pill + pushed Control works at 412dp;
   every room card and bulb row opens Control in one click; the sheet gives all-on/all-off in
   two. Carry into the spec: the Luces header is crowded at 412dp (home name + hint + Gestionar
   + Seleccionar); the bottom bar stays live while Control is pushed (reads as a second nav
   layer — hide or morph it); bulk bar + snackbar + bottom bar can stack ~300dp of chrome over
   the list.
2. **M3E smoke: passes on the pinned `1.10.0-alpha05`** — `MaterialExpressiveTheme`,
   `MotionScheme.expressive()`, `ToggleButton`, `ButtonGroup`, morphing `LoadingIndicator`,
   `ModalBottomSheet` and shared-element hero morph all ran. **Crash found**: `ButtonGroup`
   (overflow overload) dies inside `ModalBottomSheet` (`IllegalArgumentException: maxWidth must
   be >= than minWidth`, ButtonGroupKt measure) — worked around; re-test after the dependency
   upgrade (1.13.0-alpha02 line). The simple `ButtonGroup` overload is deprecated in this
   version, so a sheet-hosted group has no clean option on this alpha today.
3. **Tactility: wired and spring-snapped** — hero morph row(40dp)→hero(200dp) via
   `SharedTransitionLayout`, orb/bars on expressive springs, haptics fire (desktop no-ops).
   Not verified on desktop: the mid-flight transition frame and reduced-motion paths — verify
   with a device screen recording during implementation.
4. **Scene capture: app-bar action top-right of every Control screen** (room / bulb /
   multi-selection alike). Inline bottom-row placement rejected — falls under the fold and
   collides with the snackbar/bulk-bar zone.

Prototype bugs worth carrying (not shipping): the snackbar overlaps bottom content and swallows
clicks there — the spec's single error surface must reserve space and never overlap actions.
Long-press → multi-select is wired but gesture-unverified on desktop; keep the explicit
`Seleccionar` affordance alongside long-press (reachability + discoverability).

Next: `/to-spec`.

## References

`docs/research/official-wiz-app-flows.md` · `docs/adr/0001-m3-expressive-design-system.md` ·
`docs/GLOSSARY.md` (the `.scratch/official-wiz/` screenshot set was local scratch, removed
2026-11-23)
