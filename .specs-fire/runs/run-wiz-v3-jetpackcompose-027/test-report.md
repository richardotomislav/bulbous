# Test Report — run-wiz-v3-jetpackcompose-027

## Work Item: logging-overhead-cleanup

### Test Results

- Suite: `:composeApp:jvmTest` (+ `:composeApp:compileDebugKotlinAndroid` as Android compile gate)
- Passed: 66
- Failed: 0
- Skipped: 0
- New tests: 5 (`MemoryLogStorageTest`)

### New Test Coverage

| Test | Verifies |
|------|----------|
| `storage is disabled unless explicitly enabled` | Buffer off by default (release behavior) |
| `add when disabled stores nothing` | Disabled add is a strict no-op |
| `add after enable stores entry` | Enable → add → getAll round trip |
| `disable clears stored logs` | Disable clears + turns off |
| `debug logging defaults off` | `LogConfig.debugLoggingEnabled` default |

### Acceptance Criteria Validation

- [x] Memory log buffer off by default — `MemoryLogStorage.enabled = false`; enabled only by debug entry points (Android debuggable builds, desktop `-DenableLogServer`/`-DdebugLogs`). Export path unchanged for debug; release export now reads the functional file sink.
- [x] Debug/verbose logging (and its string interpolation) gated — V/D early-return before any string building in both platform `logMessage` impls, keyed on `LogConfig.debugLoggingEnabled`.
- [x] WidgetUpdater emission path logs nothing when no widgets placed — per-emission `.d`/`.i` logs removed entirely; only failure `.e` remains, via one hoisted logger (no per-emission `AppLogger` construction/FileWriter).
- [x] File logging targets app-internal storage — `filesDir/logs/wiz_controller.log` with 5 MB rotation; external storage path removed; no context → sink disabled, never silent external writes.
- [x] Debug builds retain full observability — debuggable Android builds and flagged desktop runs enable both memory buffer and V/D levels at startup; HttpLogServer + export see the full stream.

### Notes

- Pre-existing warnings only (deprecated `connectionInfo`, `FlowPreview` debounce); no new warnings introduced except none — `WidgetUpdater` FlowPreview warning pre-existing.
- Build: `BUILD SUCCESSFUL` — gradlew.bat via Android Studio JBR (JAVA_HOME workaround under WSL).

---

## Work Item: android-lifecycle-polish

### Test Results

- Suite: `:composeApp:jvmTest` + `:composeApp:compileDebugKotlinAndroid`
- Passed: 66, Failed: 0, Skipped: 0 (regression gate — no new common-code surface)
- Build: BUILD SUCCESSFUL; only pre-existing FlowPreview warning (debounce)

### Acceptance Criteria Validation

- [x] Widget flow subscription inactive when no widgets placed — `startListening()` checks `hasWidgets()` and aborts; `BulbousWidgetReceiver.onEnabled/onDisabled` start/stop with widget lifecycle
- [x] JVM storage I/O on `Dispatchers.IO` — all five `FileBulbStorage` methods wrapped; desktop first frame no longer blocked
- [x] Startup widget refresh awaits flow — `withTimeoutOrNull(5000) { repository.bulbs.first { it.isNotEmpty() } }` replaces 200ms busy-poll; block skipped when no widgets
- [x] SharedPreferences writes use `apply()` — 3 sites switched from `commit = true`
- [x] No strong static Activity reference — `WeakReference` holder, public getter preserved for `Platform.android.kt`
- [x] Multicast permission removed — audit verified no `MulticastLock` acquisition; UDP broadcast discovery unaffected (on-device verify pending, flagged in walkthrough)
- [x] Tray menu rebuilds only on actual change — minimal `TrayBulbEntry` projection + `distinctUntilChanged`
- [x] Existing tests pass — 66/66
