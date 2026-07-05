---
id: protocol-test-harness
title: Add commonTest harness for protocol and repository
intent: architecture-detox
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T17:32:37.052Z
---

# Work Item: Add commonTest harness for protocol and repository

## Description

Repo has ZERO test source sets. Add `commonTest` with kotlin-test, and write tests around the current public behavior of `BulbousProtocol` (JSON request/response building & parsing) and `BulbRepository` (state transitions: add/toggle/group fanout/optimistic rollback) BEFORE the decomposition refactors, so those refactors keep a green baseline.

## Acceptance Criteria

- [ ] `composeApp/src/commonTest/kotlin/` exists; `kotlin("test")` dependency wired in `composeApp/build.gradle.kts` commonTest sourceSet.
- [ ] Protocol tests: WizRequest serialization for setPilot (brightness/temp/color/scene), getPilot response parsing (valid, malformed JSON, mismatched `id` — the UDP cross-talk guard), discovery registration parsing. No real sockets — test pure functions; if parsing is currently entangled with socket code in `BulbousProtocol.kt` (557 lines), extract pure `WizMessageCodec` object as part of this item.
- [ ] Repository tests: use a fake `BulbousProtocolCore`/`WizBulbControl`/`WizDiscovery` (interfaces already exist in `protocol/core/`) + fake `BulbStorage`; cover: loadPersistedBulbs, toggleBulb optimistic update + rollback on failure, group toggle fans out to members, hidden-bulb filtering in toggleAll.
- [ ] `./gradlew.bat :composeApp:jvmTest` passes; command documented in testing-standards.md and TODO.md Technical Notes.
- [ ] No production behavior changes except optional `WizMessageCodec` extraction (pure move).

## Technical Notes

`BulbRepository` constructor already accepts protocol interfaces (3-param primary constructor) — inject fakes there; do NOT add a mocking library, hand-rolled fakes suffice. `expect/actual BulbStorage` — define a simple in-memory fake implementing the same interface used by `BulbStoragePersistenceAdapter`. Coroutines: use `kotlinx-coroutines-test` `runTest` + injectable dispatcher; repository hardcodes `Dispatchers.IO` in `repositoryScope` (BulbRepository.kt:36) — add an optional `scope`/dispatcher constructor param (already partially exists; verify) rather than refactoring scheduling.

## Dependencies

(none)
