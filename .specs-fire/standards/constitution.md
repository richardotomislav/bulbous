# Project Constitution

> Universal policies that apply to ALL code in this project.
> This file is always inherited from root — modules cannot override it.

## Git Workflow

- **Commit Style**: Imperative subject line (e.g. "Fix background service startup", "Add Koin DI module"), no Conventional Commits prefix required. Keep subjects concise; body optional for rationale.
- **Branch Strategy**: Direct commits to `main`. No pull-request gate currently in effect — this is a solo/agent-driven repo, not a team-review workflow.
- **Main Branch**: `main` is the working branch; commit and push directly. Do not invent feature-branch ceremony the project doesn't use.

## Code Review

- No PR review gate exists today — do not block work waiting for approvals that won't come.
- Self-merge (i.e. direct commit) is the normal path.
- Still self-check before committing: run the relevant Gradle task (`:composeApp:compileDebugKotlin`, `:composeApp:jvmTest`) and read the diff.

## CI/CD

- GitHub Actions CI was restored 2026-10-14 (`.github/workflows/ci.yml`): every push runs the compile + `jvmTest` gate on `ubuntu-latest` (JDK 21).
- Keep the local gate green before pushing; CI is the backstop, not a substitute.

## Security Policies

- **Never commit secrets** — no API keys, tokens, credentials, or local file paths with personal data in source control.
- WiZ LAN protocol has no auth by design (see `tech-stack.md`) — this is expected, not a vulnerability to "fix".
- Any debug/diagnostic server (e.g. `HttpLogServer`) must be gated behind debug builds or an explicit settings toggle before it ships — never expose an unauthenticated listener in a release build.

## Task Tracking (TODO.md)

- `TODO.md` (repo root) is the active task tracker. **Every run/prompt MUST update it** — check off completed items, add new ones surfaced during the work. This is a hard repo convention from `AGENTS.md`, not optional hygiene.
- `AGENTS.md` (repo root) is the single source of truth for project conventions and invariants (protocol wire details live in `docs/wiz-protocol.md`, past regressions in `docs/lessons.md`); read it before large changes and keep it in sync when architecture shifts (e.g. Koin introduction, rename sweeps).
- Windows/PowerShell is the dev environment — prefer PowerShell-compatible commands and `./gradlew.bat`.
- No emojis anywhere in the codebase: not in UI text, comments, commit messages, or docs.

## Documentation

- Design references (mockups, redesign specs, screenshots) live under `docs/design/` — link to them from work items rather than duplicating content.
- Breaking changes to persisted data formats (SharedPreferences keys, JSON storage schema) require an explicit migration note — never silently rename storage keys during refactors (see `architecture-detox` constraint on the Wiz→Bulbous rename).
- `.specs-fire/standards/` (this directory) is loaded by every FIRE builder run — keep it accurate as decisions change (e.g. Material3 stable migration, Koin rollout completion).

---
*Adapted from specs.md - fabriqa.ai FIRE Flow template*
