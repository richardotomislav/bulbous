---
id: optimize-refresh-economics
title: Optimize bulb refresh economics (UDP traffic 2-3x cut)
intent: codebase-optimization-sweep
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-028
completed_at: 2026-07-07T11:45:26.683Z
---

# Work Item: Optimize bulb refresh economics (UDP traffic 2-3x cut)

## Description

Steady-state refresh traffic is 2–3x necessary. Fix the refresh loop inputs, eliminate the redundant per-refresh `getSystemConfig` round-trip, debounce responsive polls, cap fan-out concurrency, and skip no-op emissions/persistence.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `viewmodel/BulbViewModel.kt:157-168` | HIGH | 30s refresh iterates `repository.bulbs` (combined flow: virtual groups + hidden). `refreshBulb(groupMac)` fans out to members (`BulbRepository.kt:166-170`) → bulb in 2 groups gets 3 refreshes/cycle; hidden bulbs refreshed needlessly | Filter loop to physical, non-hidden: `!mac.startsWith(GROUP_MAC_PREFIX) && !isHidden` |
| `protocol/BulbousProtocol.kt:325-343` | HIGH | `refreshBulb()` always does 2 sequential round-trips: `getPilot` + `getSystemConfig`. systemConfig is static capability data already preserved across refreshes (`BulbRefresher.kt:59-62`) | Only call `getSystemConfig` when capabilities unknown (`moduleName == null`) |
| `repository/BulbRepository.kt:361-366` | MED | `scheduleResponsivePoll` launches new uncancelled coroutine per control action; slider drags stack dozens of overlapping delayed refreshes per mac | Per-mac `Job` map; cancel prior poll before scheduling (debounce per mac) |
| `repository/DiscoveryCoordinator.kt:83-89` | MED | Post-discovery launches `refreshBulb` for every discovered bulb — re-does `getPilot` discovery just parsed, unbounded parallelism | Refresh only to fetch missing capabilities; cap with Semaphore |
| `repository/BulbRefresher.kt:50-70` | MED | Every refresh emits fresh bulb copy even when unchanged; emission drives debounced `saveAllBulbs` (`BulbRepository.kt:525-537`) → disk write every 30s cycle regardless | Compare refreshed vs old; skip update/emit when equal |
| `repository/BulbRepository.kt:181-193` | MED | `refreshAllBulbs` fans out one coroutine per bulb, no concurrency cap (same in ViewModel loop, DiscoveryCoordinator) | Wrap fan-out in `Semaphore(SUBNET_SCAN_CONCURRENCY)` |
| `viewmodel/BulbViewModel.kt:151-178` | LOW | Fixed 30s cadence, no adaptive backoff when idle/offline/unchanged | Optional: back off (double up to cap) on no-change cycles; reset on interaction |

## Acceptance Criteria

- [ ] Periodic refresh loop touches only physical, non-hidden bulbs (no group-MAC fan-out duplication)
- [ ] `getSystemConfig` sent only when bulb capabilities unknown; steady-state cycle = 1 `getPilot` per bulb
- [ ] Responsive poll debounced per mac — rapid slider actions leave at most 1 pending poll per bulb
- [ ] Post-discovery refresh no longer repeats `getPilot` for freshly discovered bulbs
- [ ] Unchanged refresh results produce no StateFlow emission and no persistence write
- [ ] Refresh fan-out concurrency capped
- [ ] Existing commonTest suite passes; add/extend tests for refresh filtering and no-op skip

## Technical Notes

Keep `refreshBulb(mac)` public behavior for explicit user-initiated refresh of a group (may still fan out); the filter belongs in the periodic loop input. Capability check must handle bulbs added manually without systemConfig. Backoff item is optional scope — skip if it complicates the loop.

## Dependencies

(none)
