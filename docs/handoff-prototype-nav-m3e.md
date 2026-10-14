# Handoff — prototype: nav-m3e (Bulbous redesign)

Date: 2026-10-14. For: a fresh session / subagent building the redesign prototype.
Read first: `docs/redesign-brief.md` (the settled plan), `docs/adr/0001-m3-expressive-design-system.md`, `GLOSSARY.md`.

## Goal

Throwaway prototype that answers four questions — nothing ships from it:

1. **Flow feel**: does **2 tabs (Luces | Ajustes) + center quick-actions button + pushed
   Control screen** feel right on desktop? Specifically: room cards with master toggle and
   aggregate brightness bar, bulb rows with inline gradient brightness bars, long-press ->
   multi-select -> bulk bar (on/off + brightness), quick-actions sheet (all on / all off).
2. **M3E smoke** on the pinned versions (material3 `1.10.0-alpha05`):
   `MaterialExpressiveTheme` + expressive `MotionScheme` + at least 3 expressive components
   (e.g. `ToggleButton`, morphing `LoadingIndicator`, `ButtonGroup`) compile and run.
3. **Tactility**: one hero morph (bulb card -> Control screen), spring on the power orb and
   brightness slider; haptics wired where the API allows (desktop may no-op).
4. **Scene capture placement**: render the proposed placement (Control screen top-right action)
   and note the alternative rejected.

## Where

Git worktree: `.scratch/prototype-nav-m3e` (branch `prototype/nav-m3e`). The prototype is a
self-contained mini Gradle project at `prototype/` inside it — its own
`settings.gradle.kts` / `build.gradle.kts`. Do **not** edit the root build
(`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`). Run via the repo
wrapper from the worktree root: `gradlew.bat --project-dir prototype :run` (adjust as needed;
document the working invocation in the report).

## Rules

- Versions exactly as pinned in `gradle/libs.versions.toml` (compose `1.11.0`, kotlin `2.3.21`,
  material3 `1.10.0-alpha05`, JDK 21). No dependency upgrades here — the upgrade is a separate ticket.
- Fake data only (a `remember`ed list of bulbs: name, room, on, brightness, color). No protocol,
  no repository, no production wiring.
- Never edit files outside the worktree path. No emojis.
- Throwaway quality — but it must run.

## Deliverable

`prototype/REPORT.md` on the branch: the working run command; which M3E APIs compiled and ran;
per-screen notes (worked / awkward / broken); the four answers above with one-line evidence;
screenshots if you can capture them (a launch-verified run plus written notes is acceptable).

## Env notes

Windows + Git Bash. JAVA_HOME = `%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr`.
Canonical gradle invocation from the repo root:
`cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat <tasks> --console=plain"`.
