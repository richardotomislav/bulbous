---
id: create-fire-standards
title: Create FIRE standards documents
intent: workspace-hygiene
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-023
completed_at: 2026-07-05T15:50:22.617Z
---

# Work Item: Create FIRE standards documents

## Description

`.specs-fire/standards/` is missing entirely. Create the five standards documents using the templates in `.specsmd/fire/agents/orchestrator/skills/project-init/templates/` as structural guides, filled with THIS project's real facts (below). These documents are loaded by every subsequent builder run.

## Acceptance Criteria

- [ ] `.specs-fire/standards/constitution.md` exists: git workflow (direct commits to main, no PR gate currently), commit style (imperative subject), never commit secrets, TODO.md must be updated per run (existing repo convention from AGENTS.md).
- [ ] `.specs-fire/standards/tech-stack.md` exists and states: Kotlin Multiplatform + Compose Multiplatform 1.11.x, targets androidMain + jvmMain (Windows desktop primary), Material3 (currently 1.10.0-alpha05 — note: migrate to stable when compatible), kotlinx-coroutines, UDP protocol on port 38899, Koin DI (decision 2026-07-05, introduced by architecture-detox intent), no ktor/network libs — raw sockets via expect/actual.
- [ ] `.specs-fire/standards/coding-standards.md` exists: package `com.rtapps.bulbous`; platform files use `.android.kt`/`.jvm.kt` suffixes; NO hardcoded UI strings (use composeResources `Res.string.*`, both `values/` and `values-es/`); NO hardcoded colors/shapes/spacing in composables (use theme tokens from `ui/theme/`); class names must match file names (Bulbous prefix, not Wiz); errors propagate via `Result<T>`, cancellation exceptions always rethrown; AppLogger for all logging (no println).
- [ ] `.specs-fire/standards/testing-standards.md` exists: commonTest source set with kotlin-test, tests required for protocol parsing and repository state transitions, run via `./gradlew.bat :composeApp:jvmTest`, mock bulb simulator at `tools/mock-wiz/` for manual integration testing.
- [ ] `.specs-fire/standards/system-architecture.md` exists with the layer map: ui/screens → BulbViewModel → BulbRepository (single instance via Koin) → BulbousProtocol → UdpSocketPool (expect/actual); persistence via BulbStorage expect/actual (SharedPreferences / JSON file); Android extras (TileService, ControlsService, Glance widget) consume repository via Koin, never construct their own.

## Technical Notes

Templates at `.specsmd/fire/agents/orchestrator/skills/project-init/templates/*.hbs`. Keep each doc under ~120 lines; these are read by every run — concision is a feature. Encode the 2026-07-05 planning decisions: Koin DI, amber Calm+Glow design tokens (reference `docs/design/` sources), single-repository rule.

## Dependencies

(none)
