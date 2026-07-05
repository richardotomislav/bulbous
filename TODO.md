# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### Active — Planned 2026-07-05 (see `.specs-fire/intents/` for full specs)
- [x] **Intent 1: workspace-hygiene** — DONE run-023 (2026-07-05): standards created, root purged, design docs → docs/design/
- [x] **Intent 2: architecture-detox** — Koin DI + single repository, god-class decomposition, dedup, test harness (COMPLETE 2026-07-06; gate-debug-log-server DONE run-023 incl. XSS fix + log rotation; protocol-test-harness DONE — commonTest added, `WizMessageCodec` extracted, 40 tests passing; introduce-koin-single-repository DONE 2026-07-05 — Koin 4.1.1, single BulbRepository via `di/AppModule.kt`, all Android consumers + desktop main.kt migrated, fallback/legacy constructors deleted, debug regression counter added, 40 tests still green; bulb-entity-model-cleanup DONE 2026-07-05 — `WizBulb.isGroup` + `GROUP_MAC_PREFIX` companion const replace 12+ `mac.startsWith("group_")` string-magic call sites across BulbRepository/TileService/ControlsService/Widget/screens; added `List<WizBulb>.physical()`/`.groups()` extensions; `BulbousBulb.kt`→`WizBulb.kt`, `BulbousError.kt`→`WizError.kt`, `BulbousMessages.kt`→`WizMessages.kt` renamed via `git mv`; `FileBulbStorage.kt` documented as JVM-only-by-location (not an `actual`); 40 tests still green, both platforms compile; repository-decomposition DONE 2026-07-06 — `BulbRepository.kt` shrunk 1102→548 lines via 7 new collaborators (`HomeAutoSwitcher` Wi-Fi loop+backoff, `GlobalActionExecutor` toggleAll/setGlobal*, `HomeGroupManager` home/group CRUD, `DiscoveryCoordinator` discover+refreshByIp, `BulbCrudOperations` add/update/remove/clear, `BulbRefresher` single-bulb refresh+discovery-fallback, `GroupVirtualBulb` pure aggregation fn); added `runCatchingCancellable`/`withOptimisticUpdate`/`applyToGroupOrBulb` helpers (single-lock TOCTOU fix + 7-site fanout dedup); deleted `BulbViewModel.schedulePostControlRefresh`+`pendingRefreshJobs` (repository's 300ms `scheduleResponsivePoll` is now sole post-control refresh owner) and fixed `while(coroutineContext[Job]?.isActive)`→`while(isActive)`; `CommonErrorHandler` 6 handlers→1 generic `handleError`+aliases; `Semaphore(32)`/`Semaphore(10)` → named `WizConstants.SUBNET_SCAN_CONCURRENCY`/`LOG_SERVER_MAX_CONNECTIONS`; stale mesh comments removed; 14 new tests (HomeAutoSwitcher backoff/trigger ×8, optimistic-rollback-exact-snapshot ×3, group-aggregation-semantics ×3) — 40→54 tests, both platforms compile; viewmodel-slimdown DONE 2026-07-06 — `BulbViewModel.kt` shrunk 808→429 lines via 2 new `viewmodel/` collaborators, both plain classes constructed inline (not Koin-managed, since they close over `viewModelScope`/error state): `DiscoveryController` (discover/setupDiscovery/addBulbToMain/removeBulbFromMain/addBulbByIp/startDeepScan/completeOnboarding/renameSetupBulb + `isDiscovering`/`discoveryLogs`/`currentScanningIp`/`discoveredSetupBulbs` flows) and `HomeGroupController` (named to avoid colliding with `repository/HomeGroupManager.kt`: setActiveHome/createHome/updateHomeBssid/updateHomeSsid/renameHome/deleteHome/moveBulbToHome/createGroup/deleteGroup/updateHomeOrder); BulbViewModel keeps the exact same public StateFlows/methods (thin one-line delegations), so zero screen call-site changes were needed. Fixed `flashBulb`'s unsafe `repository.protocolCore as? WizBulbControl` cast (silent no-op on cast failure) by adding a proper `suspend fun flashBulb(ip): Result<Unit>` to `BulbRepository` using its existing `bulbControl: WizBulbControl` collaborator (no cast); ViewModel now surfaces failures via `_lastError` like every other operation. Added `collectThrottled`/`updateSettingsCatching` private helpers to collapse repeated debounce/try-catch and settings-update-with-logging boilerplate. `while (isActive)` periodic-refresh fix confirmed still present (no regression). Added 1 new string key (`error_flash_bulb_failed`) to both `values/strings.xml` and `values-es/strings.xml`. No tests added/changed (no ViewModel test coverage exists yet); 55/55 existing tests still green, both platforms compile; **android-integration-facade DONE 2026-07-06 (last item, Intent 2 now COMPLETE)** — new `commonMain repository/BulbActionsFacade.kt` (Koin `single`, registered in `di/AppModule.kt`) is now the ONE place active-home + `!isHidden` visibility filtering happens: `awaitReady()`, `visibleEntities(): Flow<List<WizBulb>>`, `visibleEntitiesNow()` (suspend snapshot), `toggleEntity(mac)`, `toggleAllVisible(targetState)`. Migrated `tile/BulbousTileService.kt`, `controls/BulbousControlsService.kt`, `widget/ToggleBulbAction.kt`, and `widget/BulbousWidget.kt` onto the facade, deleting each file's local `bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }` re-derivation (repository still injected alongside the facade in TileService/ControlsService/BulbousWidget for the handful of non-filter/toggle calls the facade intentionally doesn't own: `isInitialized`, `discoverBulbs()`, `setBrightness()`, `isScanning`). Localized `BulbousTileService.kt`'s dialog strings ("Control WiZ Devices", "All Bulbs (On/Off)", "Cancel", "Action failed", per-item labels) and `BulbousControlsService.kt`'s subtitles ("Bulb Group", "Group | On (%)", "Group | Off", "On | %") — added 15 new keys to Android `androidMain/res/values/strings.xml` and created the missing `values-es/strings.xml` sibling (didn't exist before this work item) with natural Spanish (bombilla/bombillas, Encendido/Apagado, consistent with existing `composeResources` ES strings). Replaced `BulbousControlsService.FlowAdapters` (~40-line hand-rolled `Flow`→`java.util.concurrent.Flow.Publisher` adapter that leaked a fresh `CoroutineScope` per subscription, never cancelled) with kotlinx-coroutines-jdk9's `Flow.asPublisher()`, collected on the service's existing `serviceScope` so `Subscription.cancel()` properly cancels the per-subscription collection job; added `kotlinx-coroutines-jdk9:1.10.2` to `libs.versions.toml` + `composeApp/build.gradle.kts` androidMain deps. Added 6 new `BulbActionsFacadeTest` tests (visibleEntities hidden-filter, visibleEntities active-home-filter, visibleEntitiesNow snapshot parity, toggleAllVisible skips hidden, toggleEntity delegation, awaitReady) — 55→61 tests, all green; `:composeApp:compileDebugKotlin` and `:composeApp:compileKotlinJvm` both pass.**
- [ ] **Intent 3: design-system-foundation** — Amber Calm+Glow tokens, shared switch/slider/squircle components, real glassmorphism (4 items)
- [ ] **Intent 4: screen-redesign-calm-glow** — Floating pill nav, Manage overflow bugfix + split, scene tile grid, per-screen Calm redesign, complete ES localization (8 items)

### High Priority
- [x] **Redesign App with Samsung One UI 8.5 Style**
  - [x] **Analyze resources and define plan**
  - [x] **Redesign Theme and Visual Foundations**
  - [x] **Redesign Dialogs with Frosted Glassmorphism**
  - [x] **Redesign Bulb List Screen**
  - [x] **Redesign Bulb Control Screen**
  - [x] **Redesign Manage Bulbs Screen**
  - [x] **Redesign Settings Screen**
  - [x] **Redesign Onboarding and Scanning Screens**
- [x] **Fix Background Service Startup and Stale Status**
  - [x] **Implement repository initialization lock**: Add isInitialized Flow and awaitInitialization() to BulbRepository.kt.
  - [x] **Update Device Controls**: Suspend publishers until repository initialization is complete.
  - [x] **Update Quick Settings Tile**: Await repository initialization before checking bulbs/dialog or handling clicks.
  - [x] **Ensure JVM initialization**: Add LaunchedEffect to jvmMain/main.kt to call loadPersistedBulbs().
- [x] **Fix Android Native Layer and Reinforce Communication**
  - [x] **Implement new Android icons**: Launcher adaptive and legacy mipmap icons.
  - [x] **Add missing WiZ scenes**: Expanded scenes list to all 35 scenes + scene 40 (Dim to Warm).
  - [x] **Refactor sliders and haptics**: Smoother vibration using `EFFECT_TICK` on API 29+ and 100K temp clamping.
  - [x] **Add bulb grouping**: Virtual bulb groups that act as single entities and command in parallel.
- [x] **Audit Findings (Resolved)**
  - [x] **WizProtocol.kt UDP Cross-talk:** Added `id` validation in `sendCommand` and `discover` to prevent packet misattribution.
  - [x] **Coroutine Leaks:** Implemented `close()` propagation across `BulbRepository`, `BulbPersistence`, and `BulbousProtocol` to ensure all scopes are canceled on shutdown.
  - [x] **Discovery Optimization:** Refactored discovery to use a 10s time-based loop instead of a fixed 500-iteration wait.
  - [x] **MeshNetworkManager.kt Risk:** Verified safety with serial dispatcher (meshDispatcher).
- [x] **HiDPI Support (Implemented & Refined)**
  - [x] Configured `sun.java2d.dpiaware=true` to properly scale on Windows multi-monitor setups (1440p/2K + 1080p).
  - [x] Removed invalid `skiko.rendering.mode` typo.
  - [x] Enhanced tray icon resolution and rendering quality.
- [x] **Implement Multi-Screen Discovery Onboarding**
  - [x] **Phase 1: Backend & Progress Reporting**
    - [x] Update `AppSettings` to include `isOnboardingCompleted`.
    - [x] Refactor `WizDiscovery` and `WizProtocol` to support progress reporting (current IP, bulb found) during `scanSubnet`.
    - [x] Update `BulbViewModel` to expose `discoveryLogs` (Flow) and `currentScanningIp`.
  - [x] **Phase 2: Discovery UI Components**
    - [x] Create `OnboardingScreen` with prominent "Start Discovery" button.
    - [x] Create `ScanningScreen` with IP progress indicator, real-time log list, and "Finish" button.
  - [x] **Phase 3: Navigation & Integration**
    - [x] Update `App.kt` navigation state machine to handle `onboarding` -> `scanning` -> `main` flow.
    - [x] Implement first-boot detection logic using `AppSettings`.
    - [x] Add transition animations between onboarding phases.
- [x] **Revise Android Widget Implementation**
  - [x] Enhance `BulbRepository` with `isScanning` state.
  - [x] Refine `WidgetUpdater` for better reactivity.
  - [x] Complete UI overhaul with icons and adaptive layout.
- [x] **Fix CRITICAL network bugs**
- [x] **Fix compilation warnings**
- [x] **Implement missing Android features**
- [x] **Implement missing cross-platform features**
- [x] **Add support for dimtowarm scene:** Add support for scene id=40 (dimtowarm), which automatically changes temperature with light intensity.
- [x] **Project Cleanup:** Eliminate auxiliary files polluting the project root and organize documentation.



### Medium Priority
- [x] **Audit Findings (Verified)**
  - [x] **UI/UX Slider Snap-back:** Stabilized using InteractionSource in BulbCard and BulbControlScreen.
  - [x] **Logging Redundancy:** Unified under AppLogger; removed legacy managers.
  - [x] **Persistence Optimization:** Implemented debounced cache in BulbStoragePersistenceAdapter.
- [x] **Implement log export functionality**
- [x] **Fix WizTileService**
- [x] **Fix WizControlsService**
- [x] **Improve subnet scanning performance**
- [x] **Fix Android Studio Inspection Issues**

### Low Priority
- [x] **Audit Findings (Verified)**
  - [x] **Naming Consistency:** Standardized platform suffixes (e.g., `.android.kt`) for `AppLogger`, `BulbStorage`, and `HapticFeedback`.
  - [x] **Package Organization:** Move core utility classes from root `com.example.wiztroller` package to `.core` or `.util`.
  - [x] **Constant Duplication:** Remove redundant group/mesh constants in `MeshNetworkManager`.
- [x] **Localization:** Hardcoded strings in `ScanningScreen`, `SetupScreen`, and `BulbCard` (e.g., "Scanning...", "No bulbs found") need migration to `strings.xml`.
- [x] Remove CI/CD pipeline configuration
- [x] Add localization support
- [x] Implement dark/light theme toggle
- [x] Add custom icon support
- [x] Remove mesh network support

---

## 📝 Recent Changes

### Added
- [x] **2026-05-24**: **Fix Windows HiDPI Scaling on Multi-Monitor Setups**
  - Set `sun.java2d.dpiaware = "true"` in `main.kt` and removed invalid `skiko.rendering.mode` typo to ensure crisp per-monitor scaling.
- [x] **2026-05-23**: **Fix Group Creation LazyColumn Crash**
  - Resolved IllegalArgumentException (duplicate keys) in ManageBulbsScreen.kt when creating virtual groups by introducing a filtered physicalBulbs list.
- [x] **2026-05-03**: **Critical Codebase Sweep & Stability Audit**
  - Fixed thread pool exhaustion in `WizProtocol.scanSubnet` by implementing a `Semaphore(32)`.
  - Fixed UI freezes and blocked operations by removing global `mutex.withLock` from wrapping long-running network operations in `BulbRepository.kt` (`discoverBulbs`, `refreshBulb`, `toggleBulb`, `setBrightness`, etc.).
  - Fixed Android Controls hang by correctly emitting `subscriber.onComplete()` in `WizControlsService.kt`.
  - Optimized Quick Settings toggle performance by migrating `WizTileService.kt` to use `repository.toggleAll()`.
- [x] **2026-05-03**: **Multi-Screen Discovery Onboarding Implementation**
  - Implemented `OnboardingScreen` and `ScanningScreen` for a guided first-boot experience.
  - Enhanced `WizProtocol` and `WizDiscovery` with real-time progress reporting during subnet scans.
  - Updated `App.kt` with a new navigation state machine to handle the onboarding flow.
  - Added `isOnboardingCompleted` to `AppSettings` for persistence.
  - Verified with a successful build and smooth transitions.
- [x] **2026-05-03**: **Full Sweep Fix & Codebase Audit Completion**
  - Resolved MeshNetworkManager recursive deadlocks.
  - Fixed WizProtocol UDP cross-talk.
  - Optimized HttpLogServer with a Semaphore.
  - Stabilized UI Sliders using InteractionSource.

---

## 🐛 Known Issues
Documented 2026-07-05 (fix plans in `.specs-fire/intents/`):
- Manage screen: home-name text wraps vertically one char per line in All Bulbs rows (`ManagedBulbCardContent` row overflow).
- ~99/219 strings missing Spanish translation → mixed-language UI.
- Fake glassmorphism (no blur) in `OneUiDialog`; app-wide gradient wash violates One UI glass scoping rule.
- 3 separate `BulbRepository` instances (Application / ViewModel fallback / Desktop main), each with own Wi-Fi polling loop.
- ~~`HttpLogServer` (unauthenticated, :8080) starts unconditionally in release builds.~~ FIXED run-023.
- Scene picker renders 36 unstyled chips; power button near-invisible in light mode; slider tracks illegible in light mode.

---

## 🔧 Technical Notes
- **Build**: `./gradlew.bat :composeApp:compileDebugKotlin`
- **Android**: `./gradlew.bat :composeApp:assembleDebug`
- **Desktop**: `./gradlew.bat :composeApp:run`
- **Tests**: `./gradlew.bat :composeApp:jvmTest` — `commonTest` harness (protocol + repository + HomeAutoSwitcher + BulbActionsFacade), 61 tests, see `.specs-fire/standards/testing-standards.md`

---

## 📚 Reference
For complete project documentation, see [AGENTS.md](./AGENTS.md)

---

*Last updated: 2026-07-06 (android-integration-facade — Intent 2: architecture-detox COMPLETE)*
