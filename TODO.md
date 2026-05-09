# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### High Priority
- [x] **Audit Findings (Resolved)**
  - [x] **WizProtocol.kt UDP Cross-talk:** Added `id` validation in `sendCommand` and `discover` to prevent packet misattribution.
  - [x] **Coroutine Leaks:** Implemented `close()` propagation across `BulbRepository`, `BulbPersistence`, and `BulbousProtocol` to ensure all scopes are canceled on shutdown.
  - [x] **Discovery Optimization:** Refactored discovery to use a 10s time-based loop instead of a fixed 500-iteration wait.
  - [x] **MeshNetworkManager.kt Risk:** Verified safety with serial dispatcher (meshDispatcher).
- [x] **HiDPI Support (Implemented)**
  - [x] Added `OPENGL` rendering mode and enabled `uiScale` for Desktop.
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
- [ ] **Add support for dimtowarm scene:** Add support for scene id=40 (dimtowarm), which automatically changes temperature with light intensity.

### Medium Priority
- [ ] **Audit Findings (Verified)**
  - [ ] **UI/UX Slider Snap-back:** Jitter in `BulbCard` and `BulbControlScreen` when network updates arrive during/immediately after dragging.
  - [ ] **Localization:** Hardcoded strings in `ScanningScreen`, `SetupScreen`, and `BulbCard` (e.g., "Scanning...", "No bulbs found") need migration to `strings.xml`.
  - [ ] **Logging Redundancy:** Simplify the complex layering between `AppLogger`, `EnhancedLogger`, and `LoggingManager`.
  - [ ] **Persistence Optimization:** `BulbStoragePersistenceAdapter` read-modify-write cycles are inefficient for single bulb updates.
- [-] Add unit tests for commonMain module (Removed by user request)
- [-] Add integration tests for Android services (Skipped by user request)
- [ ] Add scene preview thumbnails
- [x] **Implement log export functionality**
- [x] **Fix WizTileService**
- [x] **Fix WizControlsService**
- [x] **Improve subnet scanning performance**
- [x] **Fix Android Studio Inspection Issues**

### Low Priority
- [ ] **Audit Findings (Verified)**
  - [ ] **Naming Consistency:** Standardize platform suffixes (e.g., `.android.kt`) for `AppLogger`, `BulbStorage`, and `HapticFeedback`.
  - [ ] **Package Organization:** Move core utility classes from root `com.example.wiztroller` package to `.core` or `.util`.
  - [ ] **Constant Duplication:** Remove redundant group/mesh constants in `MeshNetworkManager`.
- [x] Add CI/CD pipeline configuration
- [x] Add localization support
- [x] Implement dark/light theme toggle
- [ ] Add custom icon support
- [ ] Add mesh network support for IoT deployments

---

## 📝 Recent Changes

### Added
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
None.

---

## 🔧 Technical Notes
- **Build**: `./gradlew.bat :composeApp:compileDebugKotlin`
- **Android**: `./gradlew.bat :composeApp:assembleDebug`
- **Desktop**: `./gradlew.bat :composeApp:run`

---

## 📚 Reference
For complete project documentation, see [AGENTS.md](./AGENTS.md)

---

*Last updated: 2026-05-03*
