# Bulbous redesign — grill brief (2026-10-14)

Status: awaiting shared-understanding confirmation. Feeds `/to-spec`.
Sources: grill rounds 1-4, ADB research of the official app, `docs/adr/0001`, `GLOSSARY.md`.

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

`GLOSSARY.md` governs. Home (network location) -> Bulbs; **Room** = multi-bulb entity, one Room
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

## Prototype brief (next step)

Location: `prototype/nav-m3e` branch out of main (throwaway code, kept as a primary source).
Must answer:

1. Does the 2-tab + center + pushed-Control flow feel right on desktop (`:composeApp:run`,
   no emulator) — incl. inline brightness bars and multi-select discoverability?
2. M3E smoke on the pinned line: `MaterialExpressiveTheme` + `MotionScheme` + 3 components
   compile and run on desktop AND Android debug.
3. Does one hero morph + spring + paired haptics feel Cider-grade?
4. Where does Scene capture live on control screens?

Findings hand back to the grill thread, then `/to-spec`.

## References

`docs/research/official-wiz-app-flows.md` · `docs/adr/0001-m3-expressive-design-system.md` ·
`GLOSSARY.md` · `.scratch/official-wiz/` (screenshots, local only)
