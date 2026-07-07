---
id: network-flow-allocation-hygiene
title: Network flow churn and hot-path allocation hygiene
intent: codebase-optimization-sweep
complexity: medium
mode: confirm
status: completed
depends_on:
  - optimize-refresh-economics
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-028
completed_at: 2026-07-07T14:13:31.217Z
---

# Work Item: Network flow churn and hot-path allocation hygiene

## Description

Second pass over network/repository hot paths: StateFlow churn, socket-pool locking, rate-limiter ordering, per-packet allocations.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `repository/BulbRepository.kt:111-114` | MED | Public `bulbs` = `combine(_bulbs,_settings)` rebuilds ALL virtual group bulbs (each scans full list) on EVERY `_bulbs` emission, no `distinctUntilChanged`. Full refresh emits N times → N full group rebuilds | Add `.distinctUntilChanged()`; consider recomputing only groups whose members changed |
| `repository/BulbRepository.kt:136-151` | MED | `updateBulbInternal` copies whole list per single-bulb mutation → O(N²) churn per refresh cycle, each re-triggering combine | Batch refresh results into one `_bulbs.update`, or keyed `Map<mac,WizBulb>` source of truth |
| `network/BaseUdpSocketPool.kt:30-48` | MED | `getSocket()` runs blocking `DatagramSocket()` bind inside `mutex.withLock`, not wrapped in `Dispatchers.IO` — serializes pool access on blocking syscall | Create socket outside lock; dispatch bind to IO |
| `protocol/BulbousProtocol.kt:349-353` | MED | `resetRateLimiter()` = fire-and-forget `protocolScope.launch { clear() }`; callers immediately send after — racy, mostly ineffective, allocates coroutine per call | Make suspend and await, or drop pre-clear |
| `protocol/BulbousProtocol.kt:52-61` | LOW | `sendCommand` acquires pooled socket + encodes payload BEFORE rate-limit check — wasted when limited | Check rate limit first |
| `protocol/BulbousProtocol.kt:47-52,141-146,219-220,282-283` | LOW | Discovery/scan payloads byte-identical except `id`, re-encoded per call | Cache payload template |
| `network/UdpSocket.jvm.kt:58-101` | LOW | JVM `broadcast()` re-enumerates all NICs + interfaceAddresses per call; discovery calls it twice back-to-back | Cache broadcast-address set, invalidate on network change |
| `network/UdpSocket.android.kt:63`, `UdpSocket.jvm.kt:111` | LOW | `receive()` allocates fresh 4096B array per call — heavy garbage in 254-IP subnet scan loops | Per-socket reusable buffer; `copyOf(length)` result |
| `network/RateLimiter.kt:32-34` | LOW | Single global Mutex serializes rate checks across all bulbs during global actions (minor — tiny critical section) | Optional: shard by key |

## Acceptance Criteria

- [ ] `bulbs` flow deduplicates identical emissions; virtual groups not rebuilt when list unchanged
- [ ] Full-cycle refresh produces batched (or keyed) updates instead of N whole-list copies
- [ ] Socket creation happens outside pool mutex, on IO dispatcher
- [ ] Rate-limit check precedes socket acquisition/encoding in `sendCommand`
- [ ] `resetRateLimiter` race removed (suspend or deleted)
- [ ] JVM broadcast-address enumeration cached
- [ ] Receive buffer reused per socket
- [ ] commonTest suite passes; protocol tests still green

## Technical Notes

`distinctUntilChanged` on data-class list is cheap here (N small). Map-based source of truth is the larger refactor — only do it if batching alone doesn't kill the churn; preserve emission order guarantees for UI. RateLimiter sharding optional, skip unless trivial.

## Dependencies

- optimize-refresh-economics (same files; serialize to avoid conflicts)
