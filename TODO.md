# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### Active — Planned 2026-07-05 (see `.specs-fire/intents/` for full specs)
- [x] **Intent 1: workspace-hygiene** — DONE run-023 (2026-07-05): standards created, root purged, design docs → docs/design/
- [x] **Intent 2: architecture-detox** — Koin DI + single repository, god-class decomposition, dedup, test harness (COMPLETE 2026-07-06; gate-debug-log-server DONE run-023 incl. XSS fix + log rotation; protocol-test-harness DONE — commonTest added, `WizMessageCodec` extracted, 40 tests passing; introduce-koin-single-repository DONE 2026-07-05 — Koin 4.1.1, single BulbRepository via `di/AppModule.kt`, all Android consumers + desktop main.kt migrated, fallback/legacy constructors deleted, debug regression counter added, 40 tests still green; bulb-entity-model-cleanup DONE 2026-07-05 — `WizBulb.isGroup` + `GROUP_MAC_PREFIX` companion const replace 12+ `mac.startsWith("group_")` string-magic call sites across BulbRepository/TileService/ControlsService/Widget/screens; added `List<WizBulb>.physical()`/`.groups()` extensions; `BulbousBulb.kt`→`WizBulb.kt`, `BulbousError.kt`→`WizError.kt`, `BulbousMessages.kt`→`WizMessages.kt` renamed via `git mv`; `FileBulbStorage.kt` documented as JVM-only-by-location (not an `actual`); 40 tests still green, both platforms compile; repository-decomposition DONE 2026-07-06 — `BulbRepository.kt` shrunk 1102→548 lines via 7 new collaborators (`HomeAutoSwitcher` Wi-Fi loop+backoff, `GlobalActionExecutor` toggleAll/setGlobal*, `HomeGroupManager` home/group CRUD, `DiscoveryCoordinator` discover+refreshByIp, `BulbCrudOperations` add/update/remove/clear, `BulbRefresher` single-bulb refresh+discovery-fallback, `GroupVirtualBulb` pure aggregation fn); added `runCatchingCancellable`/`withOptimisticUpdate`/`applyToGroupOrBulb` helpers (single-lock TOCTOU fix + 7-site fanout dedup); deleted `BulbViewModel.schedulePostControlRefresh`+`pendingRefreshJobs` (repository's 300ms `scheduleResponsivePoll` is now sole post-control refresh owner) and fixed `while(coroutineContext[Job]?.isActive)`→`while(isActive)`; `CommonErrorHandler` 6 handlers→1 generic `handleError`+aliases; `Semaphore(32)`/`Semaphore(10)` → named `WizConstants.SUBNET_SCAN_CONCURRENCY`/`LOG_SERVER_MAX_CONNECTIONS`; stale mesh comments removed; 14 new tests (HomeAutoSwitcher backoff/trigger ×8, optimistic-rollback-exact-snapshot ×3, group-aggregation-semantics ×3) — 40→54 tests, both platforms compile; viewmodel-slimdown DONE 2026-07-06 — `BulbViewModel.kt` shrunk 808→429 lines via 2 new `viewmodel/` collaborators, both plain classes constructed inline (not Koin-managed, since they close over `viewModelScope`/error state): `DiscoveryController` (discover/setupDiscovery/addBulbToMain/removeBulbFromMain/addBulbByIp/startDeepScan/completeOnboarding/renameSetupBulb + `isDiscovering`/`discoveryLogs`/`currentScanningIp`/`discoveredSetupBulbs` flows) and `HomeGroupController` (named to avoid colliding with `repository/HomeGroupManager.kt`: setActiveHome/createHome/updateHomeBssid/updateHomeSsid/renameHome/deleteHome/moveBulbToHome/createGroup/deleteGroup/updateHomeOrder); BulbViewModel keeps the exact same public StateFlows/methods (thin one-line delegations), so zero screen call-site changes were needed. Fixed `flashBulb`'s unsafe `repository.protocolCore as? WizBulbControl` cast (silent no-op on cast failure) by adding a proper `suspend fun flashBulb(ip): Result<Unit>` to `BulbRepository` using its existing `bulbControl: WizBulbControl` collaborator (no cast); ViewModel now surfaces failures via `_lastError` like every other operation. Added `collectThrottled`/`updateSettingsCatching` private helpers to collapse repeated debounce/try-catch and settings-update-with-logging boilerplate. `while (isActive)` periodic-refresh fix confirmed still present (no regression). Added 1 new string key (`error_flash_bulb_failed`) to both `values/strings.xml` and `values-es/strings.xml`. No tests added/changed (no ViewModel test coverage exists yet); 55/55 existing tests still green, both platforms compile; **android-integration-facade DONE 2026-07-06 (last item, Intent 2 now COMPLETE)** — new `commonMain repository/BulbActionsFacade.kt` (Koin `single`, registered in `di/AppModule.kt`) is now the ONE place active-home + `!isHidden` visibility filtering happens: `awaitReady()`, `visibleEntities(): Flow<List<WizBulb>>`, `visibleEntitiesNow()` (suspend snapshot), `toggleEntity(mac)`, `toggleAllVisible(targetState)`. Migrated `tile/BulbousTileService.kt`, `controls/BulbousControlsService.kt`, `widget/ToggleBulbAction.kt`, and `widget/BulbousWidget.kt` onto the facade, deleting each file's local `bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }` re-derivation (repository still injected alongside the facade in TileService/ControlsService/BulbousWidget for the handful of non-filter/toggle calls the facade intentionally doesn't own: `isInitialized`, `discoverBulbs()`, `setBrightness()`, `isScanning`). Localized `BulbousTileService.kt`'s dialog strings ("Control WiZ Devices", "All Bulbs (On/Off)", "Cancel", "Action failed", per-item labels) and `BulbousControlsService.kt`'s subtitles ("Bulb Group", "Group | On (%)", "Group | Off", "On | %") — added 15 new keys to Android `androidMain/res/values/strings.xml` and created the missing `values-es/strings.xml` sibling (didn't exist before this work item) with natural Spanish (bombilla/bombillas, Encendido/Apagado, consistent with existing `composeResources` ES strings). Replaced `BulbousControlsService.FlowAdapters` (~40-line hand-rolled `Flow`→`java.util.concurrent.Flow.Publisher` adapter that leaked a fresh `CoroutineScope` per subscription, never cancelled) with kotlinx-coroutines-jdk9's `Flow.asPublisher()`, collected on the service's existing `serviceScope` so `Subscription.cancel()` properly cancels the per-subscription collection job; added `kotlinx-coroutines-jdk9:1.10.2` to `libs.versions.toml` + `composeApp/build.gradle.kts` androidMain deps. Added 6 new `BulbActionsFacadeTest` tests (visibleEntities hidden-filter, visibleEntities active-home-filter, visibleEntitiesNow snapshot parity, toggleAllVisible skips hidden, toggleEntity delegation, awaitReady) — 55→61 tests, all green; `:composeApp:compileDebugKotlin` and `:composeApp:compileKotlinJvm` both pass.**
- [ ] **Intent 3: design-system-foundation** — Amber Calm+Glow tokens, shared switch/slider/squircle components, real glassmorphism (4 items); **real-glassmorphism-dialogs DONE 2026-07-06 (3/4)** — `OneUiDialog.kt` now uses REAL backdrop blur via `dev.chrisbanes.haze:haze` + `haze-materials` 1.7.2 (stable; project only targets Android+JVM/Desktop, both fully supported — confirmed via upstream docs that Android 13+ gets full hardware blur, Android 12/12L a mask-based fallback, and JVM/Desktop Skiko runs "in its optimal environment" since haze draws on Skia directly). New `LocalHazeState` CompositionLocal (in `OneUiDialog.kt`) hoisted at `App.kt` root via `rememberHazeState(blurEnabled = settings.isGlassmorphismEnabled)`; root content marks itself the blur SOURCE (`Modifier.hazeSource`), `OneUiDialog` is the sole EFFECT consumer (`Modifier.hazeEffect`) — safe across the `Dialog{}` window boundary because `HazeState` holds `GraphicsLayer` snapshots, not composition-tree position. Dialog surface: translucent tint (alphas unchanged) layered over the blur; border now `BulbousTheme.colors.chipBorder` token (was hardcoded `0x1FFFFFFF`/`0x14000000`); radius `BulbousShapes.dialog`. Fallback (glassmorphism off, or no `HazeState` in composition e.g. previews): flat translucent fill + `glow`-tinted highlight (alpha 0.06), exactly per the work item's documented rule. **`App.kt`'s whole-app ambient gradient wash (~lines 91-120) REMOVED entirely** — root Box is now a flat `MaterialTheme.colorScheme.background` fill; `isGlassmorphismEnabled` now controls ONLY dialog blur intensity. Found + migrated 2 raw `AlertDialog` stragglers in `ManageBulbsScreen.kt` bypassing `OneUiDialog`: the `movingBulb` home-picker dialog and `ReorderDialog` (gained a new `isGlassmorphismEnabled` param, wired from its call site); grep-confirmed zero raw `AlertDialog(`/`Dialog(` remain anywhere outside `OneUiDialog.kt`'s own base `Dialog{}` primitive. **Folded in (Job B, small residual from the token sweep)**: added `statusOnline` (#4CAF50 light / #66BB6A dark) + `statusOffline` (#9E9E9E both) tokens to `ExtendedColors`/`BulbousTheme.colors`; swapped the 2 literal online/offline status-dot sites (`BulbCard.kt` signal-icon offline tint, `ManageBulbsScreen.kt` `ManagedBulbCardContent` dot) to the new tokens — grep-confirmed zero `0xFF4CAF50`/`0xFF9E9E9E` left in `ui/` outside the token definitions and the deliberately-out-of-scope `getSignalColor`/`getBulbColor`/`BulbControlScreen` bulb-off-gray sites (different semantic: signal strength / bulb display color, not online/offline status). Gates: `:composeApp:jvmTest` 61/61 green, `:composeApp:compileDebugKotlin` (Android) clean, `:composeApp:compileKotlinJvm` (desktop) clean — single combined run, no `--rerun-tasks`; `:composeApp:run` launched cleanly with zero exceptions on startup (confirmed via log, no GUI screenshot surface available for the native Swing/Skiko window). Remaining: **shape-spacing-token-sweep (4/4)**. **amber-glow-theme-tokens DONE 2026-07-06 (1/4)** — `Theme.kt` rebuilt around the amber palette (canonical source: `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html` `lightTokens`/`darkTokens`, verified verbatim against the work item): LIGHT `BulbousAccentAmberLight` #FF8A00 / background #F2F2F7 / surface #FFFFFF / surfaceContainer #F4F4F8 / surfaceContainerHigh #E8E8EF / onBackground+onSurface #0B0B0C / outline 7% black; DARK `BulbousAccentAmberDark` #FF9D2E / background #0D0D0D / surface #1C1C1C / surfaceContainer #242424 / surfaceContainerHigh #2C2C2C / onBackground+onSurface #FFFFFF / onPrimary #1A1206 / outline 8% white; `secondary` #FFB24A both themes. New `ui/theme/ExtendedColors.kt`: `ExtendedColors` class + `LightExtendedColors`/`DarkExtendedColors` (ink2/ink3/trackInactive/switchOff/chip/chipBorder/accentWeak/glow, exact rgba values from the token table) behind `LocalExtendedColors` CompositionLocal, exposed as `BulbousTheme.colors`. `TemperatureGradientStops` (5 stops #FF8A3D/#FFCC80/#FFF6D8/#E1F2FF/#7FC8FF) defined once for slider consumers. `Shapes.kt`: `card`=20dp, `dialog`=24dp, `pill`=RoundedCornerShape(percent=50), squircle 31% helper, behind `BulbousShapes` accessor. Hanken Grotesk font wired via Compose Resources. **one-ui-control-components + shape-spacing-token-sweep DONE 2026-07-06 (2-3/4, merged single pass)** — 3 new shared components: `ui/components/BulbousSwitch.kt` (51x31dp track/27dp thumb via `Box` wrapper, colors exclusively from `MaterialTheme.colorScheme.primary`/`BulbousTheme.colors.switchOff`, overridable per-instance e.g. Dim-to-Warm's `tertiary` checked color), `ui/components/BulbousSlider.kt` (5dp pill track, ringed thumb; `BulbousGradientSlider` variant consumes `TemperatureGradientStops`; `BrightnessSliderControl` shared wrapper; absorbed the old `HapticControlSlider`/manual-gradient-bar logic from BulbControlScreen verbatim — same round-to-int/round-to-step + tick-haptic-on-change behavior), `ui/components/SquircleIconBox.kt` (squircle token, `SquircleIconBoxSize.Small/Medium/Large` = 42/48/52dp). Replaced ALL 8 `Switch(...)` call sites (SettingsScreen x4, BulbListScreen GlobalControlsCard, BulbControlScreen Night Light + Dim to Warm) with `BulbousSwitch`; replaced 3 duplicate brightness-slider implementations (BulbCard, BulbListScreen GlobalControlsCard, BulbControlScreen BrightnessControlCard) with `BrightnessSliderControl`; replaced BulbControlScreen's custom 12dp gradient-bar+slider stack with `BulbousGradientSlider`; replaced 4 `CircleShape` icon containers (BulbCard bulb-icon box, BulbCard GroupCardCompact icon, BulbListScreen EmptyState 120dp icon, ManageBulbsScreen GroupIconOption 56dp icon) with `SquircleIconBox`. Shape/spacing sweep across SettingsScreen/BulbListScreen/BulbControlScreen/ManageBulbsScreen/BulbCard: all `RoundedCornerShape(16.dp)` card shapes -> `BulbousShapes.card` (20dp, per spec — intentional visual change from 16->20dp); all pill-shaped buttons/FAB/segmented-tab/search-field/chip shapes -> `BulbousShapes.pill`; added a new `BulbousShapes.compact` (12dp `RoundedCornerShape`) token to `Shapes.kt` for form-field/small-dialog-row shapes that don't fit card or pill (documented in file); padding/gap `.dp` literals -> `Spacing.*` tokens (icon sizes, borders, and component-anatomy dims left literal per spec). `OneUiSegmentedTabRow` (ManageBulbsScreen): hardcoded `0xFF2A2A2A`/`0xFFEBEBEB` container colors -> `MaterialTheme.colorScheme.surfaceContainerHigh`; active-segment pill swap now animated via `animateColorAsState(tween(150))`. Deleted now-unreferenced deprecated aliases: `OneUiAccentBlue/BlueAlt/Teal/Green/Red/Orange` (Theme.kt), `OneUiShapes` (Shapes.kt), `WizTypography` (Theme.kt) — grepped repo-wide first to confirm zero remaining references. Deliberately left un-swept (justified, not oversights): BulbControlScreen's `ColorControlCard` preset-color swatches (`CircleShape` + `Color(r/255f,...)`) — genuine dynamic/preset bulb-color math, explicitly excluded by the work item; a handful of semantic status-indicator colors (online/offline dots in BulbCard and ManageBulbsScreen `Color(0xFF4CAF50)`/`Color(0xFF9E9E9E)`) — no dedicated success/neutral token exists yet in `ExtendedColors`, left as-is rather than inventing an unreviewed token; `OneUiDialog.kt`/`RenameDialog.kt`/`App.kt` untouched (owned by a separate glassmorphism work item per instructions). Gates: `:composeApp:jvmTest` 61/61 green (unchanged), `:composeApp:compileDebugKotlin` clean, `:composeApp:compileKotlinJvm` clean; grep confirms zero `0xFF3A3A3A|0xFFC7C7CB|0xFF767577|0xFFD7D7DE` and zero `SwitchDefaults.colors` in ui/screens+ui/components outside `BulbousSwitch.kt`/`ExtendedColors.kt`; zero `RoundedCornerShape(` with a dp literal in ui/screens+ui/components outside `ui/theme`, `OneUiDialog.kt`, `RenameDialog.kt`.
- [ ] **Intent 4: screen-redesign-calm-glow** — Floating pill nav, Manage overflow bugfix + split, scene tile grid, per-screen Calm redesign, complete ES localization (8 items)
- [ ] **Intent 5: codebase-optimization-sweep** — 52-finding audit (4 explorer agents: UI/network/native/build) planned 2026-07-07, 8 work items in `.specs-fire/intents/codebase-optimization-sweep/`. **logging-overhead-cleanup + android-lifecycle-polish DONE run-027 (2026-07-07)**: `MemoryLogStorage` off by default (`@Volatile`, early-return `add()`), new `LogConfig.debugLoggingEnabled` gates V/D levels pre-interpolation in both platform loggers (debug builds/`-DdebugLogs` opt in), Android file sink moved external→internal `filesDir/logs/` + 5MB rotation with non-lazy resolver (`appContext` set in Application.onCreate), export reads file sink in release, WidgetUpdater per-emission logs deleted + repository subscription now gated on `hasWidgets()` with `BulbousWidgetReceiver.onEnabled/onDisabled` lifecycle + lost-wakeup re-check, Application 200ms busy-poll → `withTimeoutOrNull { bulbs.first{} }`, `FileBulbStorage` I/O on `Dispatchers.IO` (desktop first-frame fix), SharedPreferences `commit→apply` (debounced upstream), MainActivity static instance → `WeakReference`, `CHANGE_WIFI_MULTICAST_STATE` permission removed (no MulticastLock exists), tray menu `TrayBulbEntry` projection + `distinctUntilChanged`. 66/66 tests (61+5 new `MemoryLogStorageTest`), both platforms compile; cavecrew review 9 findings → 6 fixed 3 accepted. **Pending on-device verify**: discovery post-permission-removal, release log export. **optimize-refresh-economics + network-flow-allocation-hygiene + colorwheel-rasterization + compose-recomposition-sweep DONE run-028 (2026-07-07)**: periodic refresh filters `!isGroup && !isHidden` + Semaphore(32) cap (was: group fan-out re-refreshing members + hidden bulbs polled), `refreshBulb(fetchCapabilities = moduleName==null)` kills the always-on getSystemConfig second round-trip (steady state now 1 getPilot/bulb), per-mac responsive-poll debounce (job map, cancel prior — slider drags no longer stack UDP polls), post-discovery refresh only for capability-missing bulbs, no-op refreshes skip emission+persistence (test-proven via new saveAllBulbsCallCount fake counter), `bulbs` combine flow distinctUntilChanged, rate-limit check before encode/socket in sendCommand+sendCommandSingleShot, `resetRateLimiter` suspend+awaited internally (repo wrapper launches for UI), socket bind outside pool mutex on IO, JVM broadcast NIC-enum cached 60s (single volatile Pair), per-socket receive-buffer reuse both platforms; ColorWheel rasterized once per size via drawWithCache+ImageBitmap (was ~1480 HSV computations + 40 sweep-gradient allocs PER DRAG FRAME — worst UI hotspot), `WizBulb` @Immutable + ALL 14 vars→val (clean compile proved repo fully copy-on-write), CollapsingHeader collapse reads deferred to draw phase (drawBehind bar/divider, graphicsLayer title alpha — scroll repaints, no recomposition), glow brushes remembered + graphicsLayer alpha (PowerSection/BulbCard), slider/swatch/tile brushes + SwitchColors remembered, scanning indicator gated on isDiscovering, onboarding updateSettings moved to LaunchedEffect. DEVIATION: keyed items() skipped — would split single-Card list visuals (subagent attempt reverted); stability fix delivers skipping instead. 70/70 tests (66+4), 3 cavecrew reviews (11 findings: 3 fixed incl. WizBulb val conversion + atomic broadcast cache, rest accepted/false-positive). **enable-release-minification + baseline-profile-setup DONE run-029 (2026-07-07) — INTENT 5 COMPLETE (8/8)**: R8 + shrinkResources ON — **release APK 18.16 MB → 4.58 MB (-75%)**; `composeApp/proguard-rules.pro` (serialization companion/serializer keeps + Signature attr, Glance ActionCallback keep, `-assumenosideeffects` Log.v/d strip, Koin deliberately rule-free — documented), `dependenciesInfo` stripped, unused `kotlinx-datetime` removed, `org.gradle.parallel=true`, compose compiler reports behind `-PcomposeReports`; desktop release ProGuard-optimized (obfuscate off) + jlink-trimmed JRE (`modules("java.instrument","jdk.unsupported")` from suggestRuntimeModules) + `desktop-proguard-rules.pro` (`-dontwarn dev.chrisbanes.haze.**`) — 122MB distributable **launched + smoke-verified clean**; `:baselineprofile` module wired (com.android.test + androidx.baselineprofile/benchmark 1.4.1, managed device pixel6Api34, startup+scroll uiautomator journey, profileinstaller in androidMain, root apply-false trio). **PENDING (needs device)**: release-APK 8-surface verify matrix (APK in composeApp/build/outputs/apk/release/), `./gradlew :composeApp:generateBaselineProfile` (downloads AOSP 34 image on first run). ENV GOTCHA: desktop packaging needs full JDK (jpackage) — JBR lacks it; set JAVA_HOME to `%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2` + `gradlew --stop` first (daemon/config-cache pin the JVM).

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
- ~~Fake glassmorphism (no blur) in `OneUiDialog`; app-wide gradient wash violates One UI glass scoping rule.~~ FIXED run-025 (real haze-backed blur + gradient wash removed).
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

*Last updated: 2026-07-06 (real-glassmorphism-dialogs done — Intent 3: design-system-foundation, 3/4 items done)*
