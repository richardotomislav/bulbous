---
id: architecture-detox
title: Architecture Detox — Koin DI, Repository Decomposition, Dedup
status: completed
created: 2026-07-05T12:00:00Z
completed_at: 2026-07-05T23:03:15.212Z
---

# Intent: Architecture Detox — Koin DI, Repository Decomposition, Dedup

## Goal

Eliminate the structural tech debt identified in the 2026-07-05 audit: three independently-constructed `BulbRepository` instances, god classes (BulbRepository 1102 lines, BulbViewModel 879, ManageBulbsScreen 1611), copy-pasted group-fanout/optimistic-update/toggle logic across 6+ files, `"group_"` string-prefix magic, a debug HTTP server shipping ungated in release builds, and zero automated tests.

## Users

Developers and AI agents maintaining this codebase. Every future feature costs less once the object graph is single-sourced and duplication is collapsed.

## Problem

Full audit report from 2026-07-05 (57 findings). Top structural issues:
- No DI: `BulbRepository` constructed in `BulbousApplication.kt:37`, `jvmMain/main.kt:35`, and as silent fallback in `BulbViewModel.kt:37` — each instance spawns its own 20s Wi-Fi polling loop and persistence collector.
- Android services reach into `BulbousApplication.instance` global static.
- 7 near-identical group-fanout blocks and 5+ optimistic-update/rollback copies inside BulbRepository; triple-maintained toggle logic across TileService/ControlsService/widget.
- `HttpLogServer` (unauthenticated, port 8080) started unconditionally in production on both platforms.
- Zero test source sets in a protocol-heavy networking app.

## Success Criteria

- Exactly ONE `BulbRepository` per process, provided by Koin; ViewModel fallback constructor and legacy secondary constructor deleted.
- `WizBulb.isGroup` (or sealed entity type) replaces every `mac.startsWith("group_")` check.
- BulbRepository under ~500 lines with `HomeAutoSwitcher`, `GroupCommandFanout`, and `withOptimisticUpdate` extracted as collaborators.
- One shared `BulbActionsFacade` consumed by tile, device controls, and widget.
- `HttpLogServer` gated behind debug builds or an explicit settings toggle.
- `commonTest` exists; protocol parsing + repository state transitions covered; `./gradlew.bat :composeApp:jvmTest` green.
- All builds compile: `compileDebugKotlin` (Android) and desktop `run` unaffected.

## Constraints

- Koin chosen 2026-07-05 (user delegated; long-term maintainability rationale). Use latest stable koin-core + koin-compose for KMP.
- Behavior-preserving refactors: no functional changes to bulb control semantics except where the audit flags bugs (mutex TOCTOU windows, double post-control refresh).
- Test harness lands BEFORE the big refactors (safety net ordering).
- Wiz→Bulbous rename limited to file/class alignment; do not rename persisted storage keys (backward compatibility of SharedPreferences/JSON data).

## Notes

Runs SECOND, after workspace-hygiene. Screens intent (screen-redesign-calm-glow) depends on the ViewModel/API surface stabilized here. Design docs exist for the two validate-mode items: `introduce-koin-single-repository-design.md`, `repository-decomposition-design.md`.
