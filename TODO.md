# TODO.md - WiZ Controller Project

> **⚠️ REQUIREMENT**: ALL LLMs and developers MUST read and update this file for EVERY prompt/run.
> This is the active task tracker. Always keep it updated EACH prompt / run.

---

## 🎯 Current Priorities

### High Priority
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
- [ ] Implement multi-bulb selection mode in UI
- [ ] Add bulb grouping/rooms feature
- [ ] Implement log export functionality

### Low Priority
- [ ] Add CI/CD pipeline configuration
- [ ] Add localization support
- [ ] Implement dark/light theme toggle
- [ ] Add custom icon support
- [ ] Add mesh network support for IoT deployments

---

## 📝 Recent Changes

### Fixed
- [x] **2024-XX-XX**: Fixed AppLogger.kt compilation errors
  - Changed `MemoryLogStorage.disable()` from `fun` to `suspend fun`
  - Fixed `tryLock()?.let { it.unlock() }` pattern to use `withLock`
  - Updated both androidMain and jvmMain AppLogger implementations
  - Updated expect declaration in commonMain

### Added
- [x] **2024-XX-XX**: Created TODO.md project task tracker
- [x] **2024-XX-XX**: Added TODO.md reference requirement to AGENTS.md

---

## 🐛 Known Issues

1. **expect/actual Beta warnings** - Kotlin 2.3.20 shows warnings for expect/actual classes. Can be suppressed with `-Xexpect-actual-classes` compiler flag.

2. **Deprecated Divider** - In BulbListScreen.kt, `Divider` is deprecated, should use `HorizontalDivider`.

3. **Redundant conversions** - In WizProtocol.kt, redundant call of conversion method warnings.

---

## 🔧 Technical Notes

### Compilation
- **Build**: `./gradlew.bat :composeApp:compileDebugKotlin`
- **Android**: `./gradlew.bat :composeApp:assembleDebug`
- **Desktop**: `./gradlew.bat :composeApp:run`
- **Clean**: `./gradlew.bat clean`

### Last Compilation Status
- **Status**: ✅ SUCCESSFUL
- **Timestamp**: 2024-XX-XX
- **Warnings**: Beta expect/actual, deprecated Divider, redundant conversions
- **Errors**: NONE

### Files Modified in Last Session
- `composeApp/src/commonMain/kotlin/com/example/wiztroller/AppLogger.kt` - Fixed compilation errors
- `composeApp/src/androidMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `composeApp/src/jvmMain/kotlin/com/example/wiztroller/AppLogger.kt` - Updated disableMemoryLogging signature
- `TODO.md` - Created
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

*Last updated: 2024-XX-XX*
