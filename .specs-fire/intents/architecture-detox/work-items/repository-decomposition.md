---
id: repository-decomposition
title: Decompose BulbRepository god class
intent: architecture-detox
complexity: high
mode: validate
status: completed
depends_on:
  - bulb-entity-model-cleanup
created: 2026-07-05T12:00:00Z
completed: 2026-07-06T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T22:40:33.602Z
---

# Work Item: Decompose BulbRepository god class

## Description

`BulbRepository.kt` is 1102 lines implementing two interfaces plus Wi-Fi home auto-switching, group command fan-out, optimistic-update/rollback (copy-pasted 5+ times), and debounced persistence. Extract collaborators, collapse the duplicated patterns into generic helpers, and fix the concurrency smells the audit flagged (split mutex acquisitions creating TOCTOU windows; two competing post-control refresh mechanisms).

See design doc: `repository-decomposition-design.md` (same folder).

## Acceptance Criteria

- [x] New `repository/HomeAutoSwitcher.kt`: owns the 20s Wi-Fi BSSID polling loop (currently BulbRepository.kt:959-1001 in init{}); started/stopped by repository; exception backoff added (no tight-loop on repeated failures).
- [x] New `repository/GroupCommandFanout.kt` (or private helper): generic `suspend fun applyToGroupOrBulb(mac, members, action)` replacing the 7 near-identical `if (isGroup) { coroutineScope { members.map{async}.awaitAll() } }` blocks in toggleBulb/setBrightness/setTemperature/setColor/setScene/turnOn/turnOff (BulbRepository.kt:380-674). — implemented as a private helper on `BulbRepository` (not a separate file — ~35 lines, shares `runCatchingCancellable`).
- [x] Generic `withOptimisticUpdate(mac, optimistic: (WizBulb)->WizBulb, action: suspend ()->Result<T>)` helper replacing the 5+ copy-pasted optimistic/rollback scaffolds; single mutex acquisition per logical operation (read-old + optimistic write under ONE lock; rollback under one lock) — eliminates the TOCTOU windows from split lock scopes.
- [x] Post-control refresh has ONE owner: keep repository-level `scheduleResponsivePoll` (300ms, BulbRepository.kt:809), DELETE `BulbViewModel.schedulePostControlRefresh` (1500ms, BulbViewModel.kt:640) and its `pendingRefreshJobs` map — removes redundant network chatter and the unsynchronized map access.
- [x] The repeated `catch (e: Exception) { if (e is CancellationException) throw e; ... }` scaffold collapsed into a `runCatchingCancellable {}` inline helper used throughout.
- [x] Stale mesh comments deleted (BulbRepository.kt:759, :957; ThemeViewModel.kt:31).
- [x] Magic numbers `Semaphore(32)` (BulbousProtocol.kt:462) and `Semaphore(10)` (HttpLogServer) moved to named constants in `BulbousConstants.kt`.
- [x] BulbRepository.kt under ~550 lines after extraction (1102 → 548); public API surface unchanged except deletions noted above (ViewModel compiles with only the schedulePostControlRefresh removal). Reaching 548 required 4 additional collaborators beyond the two named above — see design doc's "Implementation Notes".
- [x] All harness tests green (extended to cover HomeAutoSwitcher trigger logic with a fake Wi-Fi lambda pair instead of a `WifiManager` mock); both platforms compile; manual smoke not run (no device/emulator in this environment) — verified via unit tests instead (optimistic update + rollback + group fanout aggregation all covered).

## Technical Notes

Interfaces `BulbStateManager`/`BulbPersistence` (audit finding 10): keep for now — the test harness now exploits the seam. `CommonErrorHandler.kt` 6 near-identical handlers → collapse into one generic `handleError(..., factory)` while touching error paths. `while (coroutineContext[Job]?.isActive == true)` in BulbViewModel.kt:238 → `while (isActive)` (drive-by, 1 line).

## Dependencies

- bulb-entity-model-cleanup
