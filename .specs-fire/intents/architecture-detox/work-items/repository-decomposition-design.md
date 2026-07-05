---
work_item: repository-decomposition
intent: architecture-detox
created: 2026-07-05T12:00:00Z
mode: validate
checkpoint_1: pending
---

# Design: Decompose BulbRepository god class

## Summary

Shrink `BulbRepository` (1102 lines) to an orchestrator (~500 lines) by extracting the Wi-Fi home auto-switch loop and group command fan-out into collaborators, and collapsing the two copy-pasted cross-cutting patterns (optimistic-update/rollback ×5, cancellation-safe catch ×30) into generic helpers. Fix the audit's concurrency findings in the same pass: split-lock TOCTOU windows and the duplicate post-control refresh.

## Scope

**In Scope:**
- `HomeAutoSwitcher`, `GroupCommandFanout` extraction
- `withOptimisticUpdate` + `runCatchingCancellable` helpers
- Single-lock-per-logical-operation mutex discipline
- Deleting ViewModel's duplicate `schedulePostControlRefresh`
- CommonErrorHandler collapse (6→1 generic)
- Constants for semaphore magic numbers; stale mesh comment removal

**Out of Scope:**
- Public API redesign (callers other than the deleted ViewModel method unchanged)
- Protocol layer changes
- Persistence format changes

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Extraction style | Plain collaborator classes owned by repository, injected via Koin where stateful (HomeAutoSwitcher) | Keeps repository the single public entry; no new public surface for UI. |
| Optimistic pattern | `suspend fun <T> withOptimisticUpdate(mac, transform, action): Result<T>` — snapshot+apply under one lock, rollback to snapshot under one lock on failure | Eliminates 5 hand-rolled copies AND the TOCTOU windows (finding 15) in one mechanism. |
| Group fan-out | `applyToGroupOrBulb(mac) { memberMac -> ... }` resolving members once, `async/awaitAll`, aggregating Result | Replaces 7 near-identical ~25-line blocks (finding 22). |
| Post-control refresh owner | Repository `scheduleResponsivePoll` (300ms) wins; ViewModel's 1500ms mechanism deleted | Repository is closer to the wire; removes double network chatter (finding 16) and the unsynchronized `pendingRefreshJobs` map (finding 17). |
| Wi-Fi loop | Extracted `HomeAutoSwitcher(wifiManager, repositoryCallback)` with exponential backoff on repeated failures, `start()/stop()` tied to repository lifecycle | Isolates the infinite loop; single instance now guaranteed by Koin item. |

## Data Models Affected

None. Persisted formats untouched.

## Technical Approach

### Architecture

```
BulbRepository (orchestrator, ~500 lines)
 ├─ mutex + _bulbs StateFlow (unchanged ownership)
 ├─ withOptimisticUpdate / runCatchingCancellable (private helpers)
 ├─ GroupCommandFanout (pure logic: resolve members → parallel apply → aggregate)
 ├─ HomeAutoSwitcher (owns 20s poll loop, backoff; calls repository.setActiveHome)
 └─ BulbStoragePersistenceAdapter (existing, unchanged)

Order of operations inside e.g. setBrightness(mac, value):
 1. applyToGroupOrBulb(mac): if group → fan out to members recursively (single-bulb path each)
 2. single-bulb path: withOptimisticUpdate(mac, {copy(dimming=value)}) { protocol.setBrightness(...) }
 3. on success → scheduleResponsivePoll(mac)
```

## Affected Files

| File | Action | Purpose |
|------|--------|---------|
| `repository/BulbRepository.kt` | modify | extractions + helpers; target ≤550 lines |
| `repository/HomeAutoSwitcher.kt` | create | Wi-Fi polling loop + backoff |
| `repository/GroupCommandFanout.kt` | create | generic fan-out |
| `viewmodel/BulbViewModel.kt` | modify | delete schedulePostControlRefresh + pendingRefreshJobs; `while(isActive)` fix |
| `util/CommonErrorHandler.kt` | modify | 6 handlers → 1 generic + thin aliases |
| `model/BulbousConstants.kt` | modify | SCAN_CONCURRENCY=32, LOG_SERVER_CONNECTIONS=10 |
| `protocol/BulbousProtocol.kt` | modify | consume constant |
| `commonTest/...` | modify | extend harness: fanout, optimistic rollback, auto-switcher with fake WifiManager |

## Risks & Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Coarser locking changes timing under load | UI feels different during rapid slider drags | Lock only state read/write, never network I/O (preserves the 2026-05-03 fix that removed locks around network ops) |
| Removing ViewModel refresh changes perceived responsiveness | Stale UI after control | Repository's 300ms poll is FASTER than the deleted 1500ms one; verify slider→state settle manually |
| Group recursion edge (group containing group) | Infinite recursion | Fanout resolves physical members only; assert + log if member isGroup |
| Behavior drift during extraction | Regressions | Test harness green before/after is the gate; behavior-preserving commits, one extraction per commit |

## Implementation Checklist

- [x] Helpers first (withOptimisticUpdate, runCatchingCancellable) + migrate toggleBulb as pilot
- [x] Migrate remaining 6 control methods to helpers + fanout
- [x] Extract HomeAutoSwitcher with backoff
- [x] Delete ViewModel duplicate refresh path
- [x] CommonErrorHandler collapse, constants, stale comments
- [x] Extend tests; both platforms compile; manual smoke (single bulb, group, rapid slider)

## Implementation Notes (2026-07-06)

`BulbRepository.kt` went 1102 → 548 lines. Beyond the two collaborators named in this doc
(`HomeAutoSwitcher`, and the `applyToGroupOrBulb` fanout helper — kept inline rather than a
separate `GroupCommandFanout.kt` file since it's ~35 lines and shares the `runCatchingCancellable`
helper), hitting the ≤550-line target required extracting additional collaborators beyond the
original scope: `GlobalActionExecutor` (toggleAll/setGlobal*), `HomeGroupManager` (home/group
CRUD), `DiscoveryCoordinator` (discoverBulbs/discoverByMac/refreshBulbByIp), `BulbCrudOperations`
(add/update/remove/clear), `BulbRefresher` (single-bulb refresh + discovery fallback), and
`GroupVirtualBulb.kt` (pure virtual-group-bulb aggregation function). All follow the same pattern:
repository still owns `_bulbs`/`mutex`/`_settings` and exposes the same public/override methods as
thin delegations; collaborators take the repository's state directly (StateFlow/Mutex refs) plus
callbacks, so there is no state duplication and no interface changes. `updateBulbInternal` (the
"mutate one bulb by mac" primitive) stays on `BulbRepository` itself since it's called from many
collaborators under the same lock — moving it out would have required passing a callback into
itself, which added indirection without reducing risk.

---
*Generated by specs.md - fabriqa.ai FIRE Flow | Checkpoint 1 approved: pending*
