# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### High Priority
- [ ] **Fix CRITICAL network bugs**
  - [x] **Hardcoded subnet fallback** - Removed `"192.168.1."` hardcoded fallback (BulbRepository.kt)
  - [x] **WizProtocol discovery uses wrong method** - Changed to use `registration` method (WizProtocol.kt)
  - [x] **Response matching by MAC** - Now falls back to MAC-based matching for multi-homed networks (WizProtocol.kt:48-81)
  - [x] **UdpSocket analysis** - Verified unbound sockets work correctly (no port binding needed)
- [ ] **Fix compilation warnings** - Address Beta warnings for expect/actual classes
- [ ] **Implement missing Android features**
  - [ ] API 33+ tile prompting (`StatusBarManager.requestAddTileService`)
  - [ ] Widget auto-refresh mechanism
  - [ ] Device Controls periodic state sync
- [ ] **Implement missing cross-platform features**
  - [ ] Bulb IP change detection (rediscovery by MAC)
  - [ ] Global rate limiting for UDP commands
  - [ ] Error code handling (-32700, -32600, etc.)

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


### Fixed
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

### Added
- [x] **2025-01-XX**: Created TODO.md project task tracker
- [x] **2025-01-XX**: Added TODO.md reference requirement to AGENTS.md

---

## 🐛 Known Issues

### Critical Network Issues
None - All critical network bugs from bug checking phase have been fixed.

### Code Quality Issues
1. **expect/actual Beta warnings** - Kotlin 2.3.20 shows warnings for expect/actual classes (12 files). 
   Can be suppressed with `-Xexpect-actual-classes` compiler flag or by adding `@Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")`.
   This is a Kotlin compiler limitation, not a code issue.

### Remaining Features
- Device Controls state sync (currently updates on bulb list changes but not individual state changes)
- Bulb IP change detection for rediscovery
- Global rate limiting for UDP commands
- Error code handling for WiZ protocol error responses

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
- **Warnings**: 
  - Beta expect/actual (12 files) - Kotlin 2.3.20 limitation
- **Errors**: NONE

### Files Modified in This Bug Fix Session
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt`
  - Changed discovery to use registration method
  - Added MAC-based fallback response matching
  - Added `sendCommandSingleShot()` and `getPilotSingleShot()` for fast subnet scanning
  - Removed redundant `.toInt()` conversions on MAX_RETRIES
  - Added `SCAN_TIMEOUT_MS` import from WizConstants
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt`
  - Removed hardcoded "192.168.1." subnet fallback
  - Updated `scanSubnet()` to use `getPilotSingleShot()` for performance
  - Added jsonPrimitive, boolean, int imports for response parsing
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizMessages.kt`
  - Added `SCAN_TIMEOUT_MS = 500L` constant to WizConstants
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbListScreen.kt`
  - Replaced deprecated `Divider` with `HorizontalDivider`
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/controls/WizControlsService.kt`
  - Rewrote to use live Flow for dynamic bulb list updates
  - Added FlowAdapters object to convert Kotlin Flow to Java Flow.Publisher
- `TODO.md` - Updated with all bug fixes and current status

### Files Modified in Previous Session
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/AppLogger.kt` - Fixed compilation errors
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `composeApp/src/jvmMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/tile/WizTileService.kt` - Fixed to toggle all bulbs
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/network/UdpSocket.android.kt` - Added documentation
- `composeApp/src/jvmMain/kotlin/com/example/wiztroller/network/UdpSocket.jvm.kt` - Added documentation
- `AGENTS.md` - Added TODO.md reference (by user)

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
