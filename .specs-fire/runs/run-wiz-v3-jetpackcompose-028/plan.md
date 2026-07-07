---
run: run-wiz-v3-jetpackcompose-028
work_item: optimize-refresh-economics, network-flow-allocation-hygiene, colorwheel-rasterization, compose-recomposition-sweep
intent: codebase-optimization-sweep
mode: confirm (batch of 4)
checkpoint: plan (combined — single approval covers all four items)
approved_at: pending
---

# Implementation Plan — Run 028 (4 confirm-mode items)

Execution model per user directive: main thread orchestrates, designs exact edits, runs tests and review; mechanical implementation delegated to cheaper agents (cavecrew-builder for 1-2-file edits, haiku-model agents for scoped multi-file batches with fully specified diffs). Items execute sequentially; jvmTest + Android compile gate after each.

## Work Item 1: optimize-refresh-economics

### Approach

1. **Periodic loop filters to physical, visible bulbs** — `BulbViewModel.kt:157-159`: iterate `currentBulbs.filter { !it.isGroup && !it.isHidden }` (uses existing `WizBulb.isGroup`). Kills group fan-out duplication (bulb in N groups refreshed N+1 times) and hidden-bulb refreshes.
2. **Skip redundant `getSystemConfig`** — `BulbousProtocolCore.refreshBulb(ip, mac)` gains `fetchCapabilities: Boolean = true` param; `BulbousProtocol.kt:325-340` only calls `getSystemConfig` when true. `BulbRefresher.kt:35` passes `oldBulb.moduleName == null` — capability data is static and already persisted; steady-state refresh becomes a single `getPilot` round trip.
3. **Debounce responsive poll per mac** — `BulbRepository.kt:361-366`: `private val responsivePollJobs = mutableMapOf<String, Job>()`; `scheduleResponsivePoll` cancels the previous job for that mac before launching (slider drags leave at most 1 pending poll per bulb). Guarded by existing repository mutex or a dedicated small lock.
4. **Concurrency-cap refresh fan-outs** — shared `Semaphore(WizConstants.SUBNET_SCAN_CONCURRENCY)` around per-bulb launches in `BulbRepository.refreshAllBulbs` (181-193), the ViewModel periodic loop, and `DiscoveryCoordinator` post-discovery refresh.
5. **Post-discovery refresh only fetches missing capabilities** — `DiscoveryCoordinator.kt:83-89`: discovery already parsed full `getPilot` state; skip bulbs whose `moduleName != null`, refresh the rest (capability fetch), capped by the semaphore.
6. **No-op refreshes emit nothing** — `BulbRefresher.kt:50-70`: compare `finalBulb` against `oldBulb`; if equal, skip `updateBulbInternal` (no `_bulbUpdates` emission → no debounced disk write every 30s cycle when nothing changed). Offline-marking path only updates when `isOnline` actually flips.

Deferred from work item (optional scope): adaptive backoff — skipped, keeps the loop simple; foreground gate already exists.

### Files to Modify

`viewmodel/BulbViewModel.kt`, `protocol/core/BulbousProtocolCore.kt` (interface), `protocol/BulbousProtocol.kt`, `repository/BulbRefresher.kt`, `repository/BulbRepository.kt`, `repository/DiscoveryCoordinator.kt`, commonTest fakes implementing the interface.

### Tests

New commonTest cases: `refreshBulb skips update when state unchanged` (no emission via fake), `refreshBulb requests capabilities only when moduleName null` (FakeBulbousProtocol records fetchCapabilities flag), periodic-filter logic extracted or verified via repository-level test for group/hidden exclusion. Existing 66 stay green.

---

## Work Item 2: network-flow-allocation-hygiene

### Approach

1. **Dedup `bulbs` flow** — `BulbRepository.kt:111-114`: add `.distinctUntilChanged()` before `stateIn` (with item 1's no-op skip, a no-change cycle now emits zero updates end-to-end).
2. **Socket creation outside pool mutex** — `BaseUdpSocketPool.kt:30-49`: poll the queue under the lock, but run `createSocket()` (blocking `DatagramSocket` bind) outside it, wrapped in `withContext(Dispatchers.IO)`.
3. **Rate-limit before socket/encode** — `BulbousProtocol.sendCommand:47-61`: move `rateLimiter.tryAcquire(ip)` check ahead of payload encoding and `socketPool.getSocket()`.
4. **Fix `resetRateLimiter` race** — make it `suspend` and await `rateLimiter.clear()` directly (callers `refreshAllBulbs`/`discoverBulbs`/`discoverByMac` are already suspend); drop the fire-and-forget `protocolScope.launch`.
5. **Cache JVM broadcast addresses** — `UdpSocket.jvm.kt:58-101`: cache resolved broadcast-address set with a short TTL (60s) — discovery's back-to-back double broadcast stops re-enumerating all NICs.
6. **Reuse receive buffer** — `UdpSocket.android.kt` / `UdpSocket.jvm.kt`: per-socket 4096B buffer field, `copyOf(length)` for the returned packet (sockets are pooled, single-user at a time).

Deferred (low value/risk ratio): keyed-Map source of truth (batching from item 1 + distinctUntilChanged addresses the churn), RateLimiter shard, payload template cache (ids make payloads unique per call anyway — skip).

### Files to Modify

`repository/BulbRepository.kt`, `network/BaseUdpSocketPool.kt`, `protocol/BulbousProtocol.kt` + `protocol/core/` interface if `resetRateLimiter` signature changes, `network/UdpSocket.jvm.kt`, `network/UdpSocket.android.kt`, fakes.

### Tests

Existing protocol/repository suites; new case: `bulbs flow does not re-emit identical list`. Rate-limit-before-socket verified by review (no socket acquisition observable in fake path).

---

## Work Item 3: colorwheel-rasterization

### Approach

`ui/components/ColorWheel.kt`: replace per-frame full-wheel render with `Modifier.drawWithCache` — cache builds the 40-ring HSV wheel once into an `ImageBitmap` keyed on canvas size (raster at px size — no HiDPI blur), `onDrawBehind` blits the bitmap then draws only the selector overlay reading `selectorPosition`. Delete the dead `(0..360 step 5).map { hsvToColor(...) }` allocation (lines 94-96). Result: drag frames cost one bitmap blit + one small circle, not ~1480 HSV computations + 40 sweep-gradient allocations.

### Files to Modify

`ui/components/ColorWheel.kt` only — ideal cavecrew-builder scope.

### Tests

No unit surface (Canvas drawing); gates: both targets compile, existing suite green, visual parity check on desktop run (wheel appearance + drag behavior identical).

---

## Work Item 4: compose-recomposition-sweep

### Approach

Batched by file, all changes from verified audit findings:

1. `model/WizBulb.kt` — `@Immutable` annotation (UI-facing `var`→`val` only if compile-clean across repository copy-on-write paths; otherwise annotation-only this pass).
2. `ui/screens/BulbListScreen.kt` — cards emitted via keyed `items(list, key = { it.mac })` instead of `forEachIndexed` inside single `item {}`; remember `groupBulbs.chunked(2)`; drop useless `derivedStateOf` wrapper (377-387); delete dead infinite-transition imports.
3. `ui/components/CollapsingHeader.kt` — defer `collapseFraction` reads to draw phase (`graphicsLayer { alpha }` / `drawBehind` lerp) so scroll frames stop recomposing the header + content.
4. Brush/color remembering: `PowerSection.kt:79` + `BulbCard.kt:203-209` glow brush `remember(glowColor)` + alpha via `graphicsLayer`; `BulbousSlider.kt:136` gradient `remember(gradientStops)`; `ColorSection.kt:170-173` swatch brush hoisted; `SceneTileGrid.kt:112` per-tile brush `remember(style)`; `BulbousSwitch.kt:33-40` `SwitchDefaults.colors` remembered.
5. `ScanningScreen.kt:87-94` — indeterminate progress composed only while `isDiscovering`.
6. `App.kt:106-108` — `viewModel.updateSettings(...)` moved into `LaunchedEffect(onboardingStep)`.

Deferred: App.kt tab-gating of hidden-tab derivations (documented state-preservation tradeoff; revisit only if profiling shows cost after this pass).

### Files to Modify

10 UI files + `model/WizBulb.kt` — split into 3-4 cheap-agent dispatches grouped by file, each with exact edit specs; main thread compiles + reviews after each dispatch.

### Tests

Existing suite green; both targets compile. Recomposition improvement spot-checked via compose compiler reports if wired (else deferred to enable-release-minification item which adds them).

---

## Sequencing and Gates

1 → 2 (same files, serialized) → 3 → 4. After each item: `:composeApp:compileDebugKotlin :composeApp:jvmTest` green → cavecrew-reviewer diff audit → fixes → next. Run completes with combined walkthrough + TODO.md update + commit per constitution.
