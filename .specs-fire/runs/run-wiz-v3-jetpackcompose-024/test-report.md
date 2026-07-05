---
run: run-wiz-v3-jetpackcompose-024
scope: batch
---

# Test Report: Run 024

## Work Item: protocol-test-harness

### Test Results
- Passed: 40/40 (`:composeApp:jvmTest` BUILD SUCCESSFUL)
- WizMessageCodecTest: 27 (request builders, envelope encoding, response parsing incl. cctRange/moduleName merge, malformed JSON, UDP cross-talk id-mismatch guard, discovery-reply validation, mac extraction)
- BulbRepositoryTest: 13 (persisted load + isInitialized, optimistic toggle + rollback, group fanout + offline-member skip, toggleAll hidden/active-home filtering)
- `:composeApp:compileDebugKotlin` BUILD SUCCESSFUL

### Acceptance Criteria Validation
- commonTest wired (kotlin-test + kotlinx-coroutines-test 1.10.2 via version ref) — PASS
- Protocol tests pure (no sockets); WizMessageCodec extracted (parsing WAS socket-entangled) — PASS
- Repository tests with hand-rolled fakes (FakeBulbousProtocol 3-interface, FakeBulbPersistence), runTest — PASS
- jvmTest command documented (testing-standards + TODO.md) — PASS
- No production behavior change beyond pure codec move (reviewer-verified verbatim) — PASS
- Dispatcher injection: repositoryScope ctor param already existed; used as-is — PASS

### Notes
- Real finding for repository-decomposition item: BulbRepository init{} infinite Wi-Fi loop hangs runTest's advanceUntilIdle unless the injected scope is cancelled (try/finally in every test). Confirms audit finding 12; decomposition item will extract the loop into HomeAutoSwitcher with start/stop lifecycle.

---

## Work Item: introduce-koin-single-repository

### Test Results
- `:composeApp:jvmTest` — 40/40 green (implementer run + orchestrator re-run post review fix)
- `:composeApp:compileDebugKotlin` — BUILD SUCCESSFUL
- `:composeApp:compileKotlinJvm` — BUILD SUCCESSFUL

### Acceptance Criteria Validation
- Koin 4.1.1 wired (koin-core commonMain, koin-android androidMain) — PASS
- appModule: protocol single bound to 3 interfaces (explicit typed singles resolving same instance), storage platform modules, repository single, VM factories — PASS
- startKoin both entry points; `BulbousApplication.instance` DELETED, grep = zero source refs — PASS
- 8 Android consumers migrated (tile, controls, 4 widget files, HapticFeedback, WifiManager Context uses) — PASS
- ViewModel fallback param + repository legacy ctor DELETED — PASS
- Shared initializeApp: persist→refreshAll→discover (Android order canonical; desktop upgraded from persist-only) — PASS
- Instance-count guard: log-only AtomicInteger warning — PASS (intentionally never throws; tests construct repos freely)
- Manual smoke (tile/controls/tray on device): DEFERRED — no device/emulator in environment; flagged for user

### Notes
Android keeps ViewModelStore lifecycle via custom Factory (config-change survival) instead of koin-compose-viewmodel — deliberate, matches design guidance.

---

## Work Item: bulb-entity-model-cleanup

### Test Results
- `:composeApp:jvmTest` 40/40; `:composeApp:compileDebugKotlin` + `:composeApp:compileKotlinJvm` BUILD SUCCESSFUL.

### Acceptance Criteria Validation
- `WizBulb.isGroup` computed get()-only property + `GROUP_MAC_PREFIX` companion const (single definition; serialization shape unchanged) — PASS
- `physical()`/`groups()` extensions used at filter sites — PASS
- 24 call sites replaced across 6 files; orchestrator grep confirms exactly 1 remaining `"group_"` literal = the constant definition — PASS
- File renames via git mv (BulbousBulb→WizBulb, BulbousError→WizError, BulbousMessages→WizMessages); classes unchanged — PASS
- FileBulbStorage.kt: confirmed plain class (not actual); KDoc note added instead of rename — PASS (per work-item alternative)
- Persisted keys/serialized names untouched — PASS

### Notes
Discovered out-of-scope mismatch: BulbousConstants.kt contains `object WizConstants` — left for a future nit.

---

## Work Item: repository-decomposition

### Test Results
- Per-step gating: `:composeApp:jvmTest` green after each of 6 implementation steps (40 → 54 tests)
- Post-review fix: 55/55 green (orchestrator added deadlock regression test)
- `:composeApp:compileDebugKotlin` + `:composeApp:compileKotlinJvm` BUILD SUCCESSFUL (full `--rerun-tasks` pass)

### Acceptance Criteria Validation
- BulbRepository.kt 1102 → **548 lines** (≤550 target) — PASS
- HomeAutoSwitcher extracted (backoff 20s→300s cap, start/stop, lambda-injectable for tests) — PASS
- Fanout: `applyToGroupOrBulb` (inline helper, ~35 lines); aggregation semantics preserved exactly (fail only if ALL members fail); nested groups logged+skipped — PASS
- `withOptimisticUpdate` + `runCatchingCancellable` (inline for non-local returns); single-lock snapshot/rollback replaces split-lock TOCTOU — PASS
- ViewModel `schedulePostControlRefresh` + `pendingRefreshJobs` DELETED (5 call sites); repository 300ms poll sole owner; `while(isActive)` fixed — PASS
- CommonErrorHandler 6→1 generic; semaphore constants (SUBNET_SCAN_CONCURRENCY, LOG_SERVER_MAX_CONNECTIONS); mesh comments gone — PASS
- New tests: 14 by implementer (HomeAutoSwitcher ×8 incl. virtual-time backoff; fanout/rollback ×6) + 1 orchestrator regression test — PASS
- Manual smoke (device): DEFERRED, no emulator; unit paths cover control flows

### Notes
6 additional collaborators extracted beyond design doc's 2 (GlobalActionExecutor, HomeGroupManager, DiscoveryCoordinator, BulbCrudOperations, BulbRefresher, GroupVirtualBulb) — required for line budget; pattern documented in design doc Implementation Notes.

---

## Work Item: viewmodel-slimdown

### Test Results
- `:composeApp:jvmTest` 55/55; both compile targets BUILD SUCCESSFUL.

### Acceptance Criteria Validation
- DiscoveryController extracted (266L: discovery/onboarding flows + setup ops); same exposed surface — PASS
- HomeGroupController extracted (185L; renamed from work item's suggestion to avoid repository.HomeGroupManager collision) — PASS
- flashBulb unsafe cast REMOVED: `BulbRepository.flashBulb(ip)` on typed bulbControl; failures → `_lastError` with new localized key (EN+ES) — PASS
- BulbViewModel 808 → 429 lines (≤450 target) — PASS
- Screen call sites: ZERO changes (grep-verified across 4 screens) — PASS
- `while(isActive)` intact — PASS

### Notes
Controllers constructed inline in ViewModel (need viewModelScope + owned-state callbacks) — deliberate deviation from Koin-factory suggestion, documented. Bonus dedup: collectThrottled/updateSettingsCatching helpers collapsed 6 boilerplate blocks.

---

## Work Item: android-integration-facade

### Test Results
- `:composeApp:jvmTest` 61/61 (6 new BulbActionsFacadeTest: hidden/active-home filtering, snapshot parity, toggleAllVisible skip-hidden, delegation, awaitReady)
- Both compile targets BUILD SUCCESSFUL

### Acceptance Criteria Validation
- BulbActionsFacade in commonMain (Koin single): awaitReady / visibleEntities Flow / visibleEntitiesNow snapshot / toggleEntity / toggleAllVisible — filtering defined ONCE — PASS
- Tile, ControlsService, ToggleBulbAction, BulbousWidget local filter+toggle logic DELETED (WidgetUpdater had none) — PASS
- 15 hardcoded EN service strings → androidMain values/ + NEW values-es/ (natural Spanish) — PASS
- FlowAdapters (~40 lines) → kotlinx-coroutines-jdk9 asPublisher; per-subscription scope leak fixed (audit finding 55) — PASS
- Repository still injected in services only for out-of-facade-scope calls (isInitialized, discoverBulbs, setBrightness, isScanning) — intentional minimal facade — PASS
- Manual device smoke (tile/controls/widget/ES locale): DEFERRED — no emulator; flagged follow-up

### Notes
Orchestrator cleanup: deleted mangled-path debris file at repo root (agent backup artifact from decomposition step, literal `C:Users...scratchpadold_bulbous.kt` filename). BulbousWidget row-rendering still has hardcoded strings ("Group | On") — flagged for complete-spanish-localization item in Run 4.
