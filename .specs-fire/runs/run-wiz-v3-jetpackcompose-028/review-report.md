# Code Review Report — run-wiz-v3-jetpackcompose-028

Reviewer: cavecrew-reviewer subagents, one diff-scoped pass per item (items 3+4 combined).

## Item 1: optimize-refresh-economics

| # | Finding | Resolution |
|---|---------|------------|
| 1 | `refreshedBulb.ip != oldBulb.ip` "dead code — protocol echoes input ip" | FALSE POSITIVE: the discovery-fallback path (`discoverByMac`) returns the discovered IP, which can differ; also pre-existing code. No change |
| 2 | `responsivePollJobs` retains completed Job entries | ACCEPTED: bounded by distinct macs (dozens); completed Jobs are tiny. No cleanup complexity warranted |
| 3 | Interface default param compile question | ANSWERED: default on interface, no default on overrides — build green proves it |

## Item 2: network-flow-allocation-hygiene

| # | Finding | Resolution |
|---|---------|------------|
| 1 | Rate-limit token consumed if `getSocket()` throws after acquire | ACCEPTED: getSocket only throws when the pool is closed (shutdown); a wasted token there is irrelevant |
| 2 | Broadcast cache: two volatile fields written non-atomically | FIXED: single `@Volatile Pair<Set, Long>` — reader can never pair fresh timestamp with stale set |
| 3 | Shared receive buffer if one socket used concurrently | ACCEPTED: pool hands a socket to exactly one caller between getSocket/returnSocket; discovery loops are single-coroutine per socket |
| 4 | Repository `resetRateLimiter` wrapper still fire-and-forget | INTENDED: wrapper serves non-suspend UI callers (same semantics as before); the race that mattered was internal suspend call sites, which now await `protocolCore.resetRateLimiter()` directly |
| 5 | `createdSockets` counter may overstate on create failure | ACCEPTED: metric/log accuracy only |

## Items 3+4: colorwheel-rasterization + compose-recomposition-sweep

| # | Finding | Resolution |
|---|---------|------------|
| 1 | `@Immutable` contradicts 14 `var` fields on WizBulb | FIXED: all vars converted to `val`; clean compile + 70/70 tests prove the whole codebase was already copy-on-write |
| 2 | ImageBitmap lifecycle / int-truncation alignment | ACCEPTED: bitmap is cache-scoped and GC-eligible on size change/disposal; ≤1px truncation sits inside the 8px wheel inset |
| 3 | `CanvasDrawScope.draw(Density, LayoutDirection, Canvas, Size)` signature question | RESOLVED: CacheDrawScope IS a Density; compiles on both targets |

## Session note

Item-4 implementation subagents were killed mid-flight by a provider session limit; partial edits were audited via git diff — one visual regression (group card split into per-row cards) was caught and reverted, remaining edits were completed in the main session. The keyed-`items()` deviation is documented in test-report.md.

## Post-fix validation

`:composeApp:compileDebugKotlin` + `:composeApp:jvmTest`: BUILD SUCCESSFUL, 70/70 after every fix round.
