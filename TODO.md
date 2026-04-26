# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### High Priority
- [x] **Fix CRITICAL network bugs**
  - [x] **Hardcoded subnet fallback** - Removed `"192.168.1."` hardcoded fallback (BulbRepository.kt)
  - [x] **WizProtocol discovery uses wrong method** - Changed to use `registration` method (WizProtocol.kt)
  - [x] **Response matching by MAC** - Now falls back to MAC-based matching for multi-homed networks (WizProtocol.kt:48-81)
  - [x] **UdpSocket analysis** - Verified unbound sockets work correctly (no port binding needed)
- [x] **Fix compilation warnings** - Added `-Xexpect-actual-classes` compiler flag (composeApp/build.gradle.kts)
- [x] **Implement missing Android features**
  - [x] **API 33+ tile prompting** - Added TileUtils.kt with promptAddTile() using StatusBarManager.requestAddTileService()
  - [x] **Widget auto-refresh mechanism** - Added WidgetUpdater.kt listening to repository.bulbs changes
  - [x] **Device Controls periodic state sync** - Already implemented: WizControlsService uses live Flow in both createPublisherForAllAvailable() and createPublisherFor()
- [x] **Implement missing cross-platform features**
  - [x] **Bulb IP change detection (rediscovery by MAC)** - Added `discoverByMac()` method to WizProtocol (WizProtocol.kt)
  - [x] **Global rate limiting for UDP commands** - Created RateLimiter.kt with token bucket algorithm, integrated into WizProtocol
  - [x] **Error code handling (-32700, -32600, etc.)** - Added WizErrorCode enum and extension functions (WizMessages.kt)

### Medium Priority
- [ ] Add unit tests for commonMain module
- [ ] Add integration tests for Android services
- [ ] Add scene preview thumbnails
- [x] **Implement log export functionality**
  - Added `getAllLogsForExport()` to AppLogger expect/actual (commonMain, androidMain, jvmMain)
  - Added Android-specific `exportLogs(context: Context)` in androidMain AppLogger
  - Uses FileProvider to share logs via Intent (with clipboard fallback)
  - Added FileProvider configuration to AndroidManifest.xml
  - Added file_paths.xml resource for FileProvider paths
- [x] **Fix WizTileService** - Now toggles ALL bulbs, not just first (WizTileService.kt)
- [x] **Fix WizControlsService** - Now uses live Flow for dynamic bulb list updates (WizControlsService.kt)
- [x] **Improve subnet scanning performance** - Added single-shot queries with 500ms timeout (BulbRepository.kt, WizProtocol.kt)

### Low Priority
- [ ] Add CI/CD pipeline configuration
- [ ] Add localization support
- [ ] Implement dark/light theme toggle
- [ ] Add custom icon support
- [ ] Add mesh network support for IoT deployments

---

## 📝 Recent Changes

### Added
- [x] **2026-04-26**: Added local HTTP log server for browser-based log viewing
  - Implemented `HttpLogServer` using `java.net.ServerSocket` in `androidMain` and `jvmMain`.
  - Serves logs at `http://localhost:8080` (Desktop) or `http://<device-ip>:8080` (Android).
  - Automatically starts during app initialization in `WizApplication` and `Main.kt`.
- [x] **2026-04-26**: Added quick pull of bulb statuses on startup
  - Modified `BulbRepository.kt`'s `loadPersistedBulbs()` to launch an asynchronous refresh for all stored bulbs after loading them from storage. This ensures the app shows up-to-date statuses without blocking startup.
- [x] **2026-04-26**: Fixed discovery bugs, UI slider bugs, and added log export button.
  - Modified `BulbRepository.kt` to merge discovered bulbs into the existing map to prevent forgetting known bulbs.
  - Updated `WizBulb.kt` to always report `supportsTemp = true` to fix temperature sliders intermittently failing to show.
  - Added "Copy Logs" dropdown menu item in `BulbListScreen.kt` app bar to export logs via Compose's `ClipboardManager`.
- [x] **2025-01-XX**: Simplified scenes to Night Light only (user request)
  - Modified WizScene enum in WizMessages.kt to only include NIGHT_LIGHT(10)
  - Added NIGHT_LIGHT_ID constant and isNightLight() helper function
  - SceneControlCard in BulbControlScreen now shows only Night Light toggle
- [x] **2025-01-XX**: Made Night Light a proper toggle with control locking (user request)
  - Replaced SceneControlCard with NightLightToggleCard in BulbControlScreen
  - Added enabled parameter to BrightnessControlCard, TemperatureControlCard, ColorControlCard, ColorWheel
  - Controls are disabled (grayed out) when Night Light is active
  - Toggle sets sceneId=10 (on) or sceneId=0 (off)
  - Added helpful message "Other controls are disabled while Night Light is active"
- [x] **2025-01-XX**: Fixed temperature sliders always visible (user request)
  - Modified BulbListScreen GlobalControlsCard to always show temperature slider when bulbs exist
  - Removed hasTempBulbs check that was hiding the temperature slider
- [x] **2025-01-XX**: Implemented global rate limiting for UDP commands
  - Created RateLimiter.kt in commonMain/network with token bucket algorithm
  - Per-key rate limiting (e.g., per bulb MAC address)
  - Configurable max requests and time window
  - Thread-safe with Mutex
  - Predefined instances: DEFAULT (10/sec), STRICT (5/sec), LOOSE (20/sec)
  - Integrated into WizProtocol class
- [x] **2025-01-XX**: Implemented error code handling for WiZ protocol
  - Added WizErrorCode enum with all codes from AGENTS.md section 3.7:
    - PARSE_ERROR (-32700)
    - INVALID_REQUEST (-32600)
    - METHOD_NOT_FOUND (-32601)
    - INVALID_PARAMS (-32602)
    - INTERNAL_ERROR (-32603)
  - Added WizResponse.getError() extension function
  - Added WizResponse.isError extension property
- [x] **2025-01-XX**: Implemented bulb IP change detection
  - Added discoverByMac(mac: String): WizBulb? method to WizProtocol
  - Broadcasts discovery request and waits for specific MAC response
  - Useful for rediscovering bulbs when IP changes via DHCP
- [x] **2025-01-XX**: Implemented API 33+ tile prompting
  - Created TileUtils.kt with promptAddTile() function
  - Uses StatusBarManager.requestAddTileService() on API 33+ (Android 13+)
  - Falls back to Quick Settings settings on older APIs
  - Added helper methods: openQuickSettings(), isTileAvailable(), isDirectPromptAvailable()
- [x] **2025-01-XX**: Implemented widget auto-refresh mechanism
  - Created WidgetUpdater.kt with automatic widget refresh on state changes
  - Listens to BulbRepository.bulbs flow and triggers refresh on changes
  - Uses AppWidgetManager.notifyAppWidgetViewDataChanged() for classic widgets
  - Uses GlanceAppWidgetManager.update() for Glance widgets
  - Initialized in WizApplication.onCreate() for automatic start

### Fixed
- [x] **2026-04-26**: Fixed log export functionality always producing empty files
  - Found that `MemoryLogStorage` was disabled by default and used a `suspend` locking mechanism, preventing logs from being stored.
  - Enabled memory logging by default.
  - Updated `MemoryLogStorage.add()` to use `GlobalScope.launch` so it can be called synchronously.
  - Updated `AppLogger` implementations in `androidMain` and `jvmMain` to properly call `MemoryLogStorage.add()` on every log call.
- [x] **2025-01-XX**: Fixed AppLogger.kt compilation errors
  - Changed `MemoryLogStorage.disable()` from `fun` to `suspend fun`
  - Fixed `tryLock()?.let { it.unlock() }` pattern to use `withLock`
  - Updated both androidMain and jvmMain AppLogger implementations
  - Updated expect declaration in commonMain
- [x] **2025-01-XX**: Fixed hardcoded subnet fallback in BulbRepository
  - Removed `"192.168.1."` hardcoded fallback (lines 86, 93)
  - Now returns null if subnet cannot be determined, skipping subnet scan entirely
  - Users on 10.0.x.x, 172.16.x.x, 192.168.0.x networks will now work correctly
- [x] **2025-01-XX**: Fixed WizProtocol discovery method
  - Changed from `getPilot` broadcast to `registration` method per WiZ protocol spec (AGENTS.md 3.6)
  - Added local IP detection for phoneIp parameter
  - Added note in KDoc referencing AGENTS.md specification
- [x] **2025-01-XX**: Fixed WizTileService to control all bulbs
  - Changed from toggling only first bulb to toggling ALL discovered bulbs
  - Updated tile state to show aggregated state (all on/any off)
  - Updated label from "WiZ Light" to "WiZ Lights"
  - Added count in subtitle
- [x] **2025-01-XX**: Fixed WizControlsService stale bulb list
  - Changed from snapshot-based to live Flow for bulb list updates
  - Both `createPublisherForAllAvailable` and `createPublisherFor` now watch for changes
  - New bulbs will automatically appear in Device Controls
- [x] **2025-01-XX**: Fixed deprecated Divider in BulbListScreen
  - Replaced `Divider` with `HorizontalDivider` (line 44 import, line 248 usage)
- [x] **2025-01-XX**: Improved subnet scanning performance
  - Added `SCAN_TIMEOUT_MS = 500L` constant to WizConstants
  - Added `getPilotSingleShot()` and `sendCommandSingleShot()` methods to WizProtocol
  - Updated `scanSubnet()` in BulbRepository to use single-shot queries (no retries)
  - Worst case reduced from ~2 minutes to ~126 seconds for full /24 subnet scan
- [x] **2025-01-XX**: Fixed redundant conversion warnings
  - Removed `.toInt()` calls on WizConstants.MAX_RETRIES (already an Int)
  - Fixed in WizProtocol.kt lines 50 and 84
- [x] **2025-01-XX**: Fixed compilation warnings
  - Added `-Xexpect-actual-classes` compiler flag to androidTarget and jvm targets in composeApp/build.gradle.kts
  - Suppresses Beta warnings for expect/actual classes

### Added
- [x] **2025-01-XX**: Created TODO.md project task tracker
- [x] **2025-01-XX**: Added TODO.md reference requirement to AGENTS.md

---

## 🐛 Known Issues

### Critical Network Issues
None - All critical network bugs from bug checking phase have been fixed.

### Code Quality Issues
1. **expect/actual Beta warnings** - Kotlin 2.3.20 shows warnings for expect/actual classes (12 files). 
   This is a Kotlin compiler limitation, not a code issue. **FIXED**: Added `-Xexpect-actual-classes` compiler flag.

---

## 🔧 Technical Notes

### Compilation
- **Build**: `./gradlew.bat :composeApp:compileDebugKotlin`
- **Android**: `./gradlew.bat :composeApp:assembleDebug`
- **Desktop**: `./gradlew.bat :composeApp:run`
- **Clean**: `./gradlew.bat clean`

### Last Compilation Status
- **Status**: ✅ SUCCESSFUL
- **Timestamp**: 2025-01-XX (current session)
- **Warnings**: NONE (compiler flag suppresses Beta expect/actual warnings)
- **Errors**: NONE

### Files Modified in Current Session
- `composeApp/build.gradle.kts` - Added `-Xexpect-actual-classes` compiler flag
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/network/RateLimiter.kt` - NEW: Token bucket rate limiter
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt` - Added rateLimiter property and import
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizMessages.kt` - Added WizErrorCode enum, extensions
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt` - Added discoverByMac() method
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/tile/TileUtils.kt` - NEW: API 33+ tile prompting
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/widget/WidgetUpdater.kt` - NEW: Widget auto-refresh
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/WizApplication.kt` - Initialize WidgetUpdater

### Files Modified in Previous Sessions
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/AppLogger.kt` - Fixed compilation errors
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `composeApp/src/jvmMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/tile/WizTileService.kt` - Fixed to toggle all bulbs
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/network/UdpSocket.android.kt` - Added documentation
- `composeApp/src/jvmMain/kotlin/com/example/wiztroller/network/UdpSocket.jvm.kt` - Added documentation
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/controls/WizControlsService.kt` - Rewrote to use live Flow
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizMessages.kt` - Simplified scenes to Night Light only
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbControlScreen.kt` - Added NightLightToggleCard and control locking
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/components/ColorWheel.kt` - Added enabled parameter
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbListScreen.kt` - Fixed temperature sliders visibility
- `composeApp/src/androidMain/AndroidManifest.xml` - Added FileProvider configuration
- `composeApp/src/androidMain/res/xml/file_paths.xml` - NEW: FileProvider paths
- `TODO.md` - Updated with all changes
- `AGENTS.md` - Added TODO.md reference (by user)

### Commits
- `d64e8ee` - Update TODO.md with completed tasks
- `6f87419` - Implement widget auto-refresh mechanism
- `12d300b` - Implement API 33+ tile prompting
- `16dfa1e` - Implement error code handling for WiZ protocol
- `2f3cea8` - Integrate RateLimiter into WizProtocol
- `cc88970` - Add RateLimiter for global UDP command rate limiting
- `75c0bea` - Implement user requests: Night Light toggle, control locking, temp sliders, log export + fixes

---

## 📚 Reference

For complete project documentation, see [AGENTS.md](./AGENTS.md)

---

## 📌 Usage Instructions

1. **Before starting any work**: Read TODO.md
2. **After each prompt/run**: Update TODO.md with progress
3. **Track all tasks**: Use checkboxes [-] for incomplete, [x] for complete
4. **Be specific**: Include dates, files modified, and what was done

---

*Last updated: 2025-01-XX*
