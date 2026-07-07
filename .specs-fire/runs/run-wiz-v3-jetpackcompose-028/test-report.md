# Test Report — run-wiz-v3-jetpackcompose-028

Gate per item: `:composeApp:compileDebugKotlin` + `:composeApp:jvmTest` (Android + JVM targets).

## Work Item: optimize-refresh-economics

- Passed: 70 (66 prior + 4 new), Failed: 0
- New tests (`BulbRepositoryTest`): capability fetch skipped when moduleName known; capabilities requested when unknown; unchanged refresh skips debounced persistence write; changed refresh triggers exactly one write
- Test-fake updates: `FakeBulbousProtocol.refreshCapabilityRequests` recorder, `FakeBulbPersistence.saveAllBulbsCallCount`
- Note: first run exposed `addBulb`'s proactive capability refresh (BulbCrudOperations) contaminating assertions — tests now seed the fake before add and settle the debounce (`addAndSettle` helper)

### Acceptance Criteria
- [x] Periodic loop refreshes only physical, non-hidden bulbs (`!isGroup && !isHidden` filter)
- [x] Steady-state = 1 getPilot per bulb (`fetchCapabilities = moduleName == null`)
- [x] Responsive poll debounced per mac (job map + cancel prior)
- [x] Post-discovery refresh only for capability-missing bulbs
- [x] No-op refresh → no emission, no persistence write (test-proven)
- [x] Fan-out capped (Semaphore(SUBNET_SCAN_CONCURRENCY) at all 3 sites)

## Work Item: network-flow-allocation-hygiene

- Passed: 70, Failed: 0 (regression gate)

### Acceptance Criteria
- [x] `bulbs` flow deduped (`distinctUntilChanged` before `stateIn`)
- [x] Socket bind outside pool mutex on Dispatchers.IO
- [x] Rate-limit precedes encode + socket acquisition (sendCommand AND sendCommandSingleShot)
- [x] `resetRateLimiter` suspend/awaited internally; repository wrapper keeps non-suspend UI API
- [x] JVM broadcast NIC enumeration cached (60s TTL, single volatile pair)
- [x] Per-socket receive buffer reused (both platforms)
- [ ] Batched whole-list updates — deliberately deferred (distinctUntilChanged + no-op skip removed the observed churn; keyed-map refactor not justified)

## Work Item: colorwheel-rasterization

- Passed: 70, Failed: 0 (no unit surface — Canvas drawing)

### Acceptance Criteria
- [x] Wheel rasterized once per size (drawWithCache + ImageBitmap, px-exact)
- [x] Drag frames draw bitmap blit + selector only (selectorPosition read in draw phase)
- [x] Dead 73-element allocation removed
- [x] Ring/border/selector drawing math copied verbatim — pixel parity
- [ ] Visual parity on-device — pending manual check (desktop run)

## Work Item: compose-recomposition-sweep

- Passed: 70, Failed: 0

### Acceptance Criteria
- [x] `WizBulb` truly immutable: `@Immutable` + all 14 `var` fields converted to `val` — compiles clean, proving the repository layer is fully copy-on-write
- [x] CollapsingHeader: all per-frame `collapseFraction` reads moved to draw phase (drawBehind bar color, graphicsLayer title alpha, drawBehind divider); clickability boolean isolated in derivedStateOf
- [x] Glow brushes remembered + graphicsLayer alpha (PowerSection, BulbCard); slider/swatch/tile brushes remembered; SwitchColors copied once
- [x] derivedStateOf misuse dropped, onboarding side effect in LaunchedEffect, dead imports removed, scanning indicator gated (space-preserving)
- [!] DEVIATION: keyed `items()` conversion NOT applied — bulb and group cards live inside single Cards with dividers; per-item lazy conversion would split the card visually (an early subagent attempt did exactly that and was reverted). Stability fix (@Immutable/val) delivers the skippability win instead; `chunked(2)` is now remembered.
