---
run: run-wiz-v3-jetpackcompose-027
work_item: logging-overhead-cleanup
intent: codebase-optimization-sweep
mode: autopilot
checkpoint: none
approved_at: n/a (autopilot)
---

# Implementation Plan: Kill logging overhead on hot paths and in release

## Approach

Logging currently costs on every call in every build: `MemoryLogStorage.enabled = true` by default (string format + `tryEmit` + coroutine launch + mutex per call), `Log.d/v` interpolation runs unconditionally, and the Android file sink targets external storage where every write silently fails on API 29+.

Strategy — make all debug-grade logging opt-in at runtime, keep warnings/errors always on:

1. **`MemoryLogStorage` default off.** `enabled = false`; `add()` early-returns before formatting/`tryEmit`/coroutine when disabled. Enabled explicitly where debug tooling starts: `BulbousApplication.onCreate` when `FLAG_DEBUGGABLE` (Android), `main.kt` when log server or `-DdebugLogs=true` (desktop). Live `logFlow` consumers (HttpLogServer) only exist in those same debug contexts.
2. **New `LogConfig` object (common, in AppLogger.kt)** with `debugLoggingEnabled = false`. Both platform `logMessage` impls early-return for V/D levels when off — skips tag/context string building entirely. I/W/E always pass.
3. **Android file sink → internal storage.** `logFile` moves from `getExternalStoragePublicDirectory(DOCUMENTS)` (fails silently, no permission) to `appContext.filesDir/logs/`, with the same 5 MB single-rollover rotation the JVM logger already has. `appContext` is a new member on the actual companion, set once in `BulbousApplication.onCreate`. No context set → no file sink (never external storage).
4. **Export keeps working in release.** `BulbViewModel.getLogsForExport` switches its reader to `AppLogger("LogExport", true)` so exports include the (now functional) file log; in debug it also includes the memory buffer. Blank-export guarded at call site already.
5. **WidgetUpdater silenced.** Hoist one `AppLogger("WidgetUpdater")` instance (no file sink), delete the per-emission `.d`/`.i` logs (previously constructed a fresh logger + attempted a FileWriter on every debounced repository emission), keep the `.e` failure log.

## Files to Create

| File | Purpose |
|------|---------|
| `composeApp/src/commonTest/kotlin/com/rtapps/bulbous/util/MemoryLogStorageTest.kt` | Unit tests: disabled-by-default stores nothing, enable stores, disable clears, LogConfig default off |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/util/AppLogger.kt` | `MemoryLogStorage.enabled = false` default; `add()` early-return before formatting; new `LogConfig` object |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/util/AppLogger.android.kt` | V/D gate in `logMessage`; file sink to internal `filesDir` + 5 MB rotation; `appContext` companion member |
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/util/AppLogger.jvm.kt` | V/D gate in `logMessage` |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/widget/WidgetUpdater.kt` | Single hoisted logger, remove per-emission d/i logs, keep error log |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt` | Set `AppLogger.appContext`; enable `LogConfig.debugLoggingEnabled` + `MemoryLogStorage` when debuggable |
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` | Enable debug logging + memory storage when log server enabled or `-DdebugLogs=true` |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` | Export reader includes file sink (`logToFile = true`) |

## Tests

| Test File | Coverage |
|-----------|----------|
| `MemoryLogStorageTest.kt` | Storage disabled by default; add-when-disabled is a no-op; enable→add→getAll round trip; disable clears; LogConfig defaults |
| Existing `jvmTest` suite | Regression gate — must stay green |

## Technical Details

- `AppLogger` is an `expect class`; actual classes may carry extra platform members (`exportLogs(context)` precedent) — `appContext` on the Android actual companion is legal.
- V/D gate must sit before ALL string interpolation (`fullTag`, `contextString`) to actually save the allocations.
- `MemoryLogStorage.add()` currently formats + `tryEmit`s even when disabled; moving the `enabled` check first also stops flow emissions when off — acceptable because the only `logFlow` consumer (HttpLogServer) runs solely in contexts that enable memory logging.
- Hot-path W/E logs unaffected: warnings/errors always emit to Logcat/console.

---

## Work Item: android-lifecycle-polish

### Approach

Seven small verified lifecycle/startup fixes, no behavior changes:

1. **Widget listener gated on widget existence.** `WidgetUpdater` gains `suspend fun hasWidgets()`; `startListening()` aborts (and resets its flag) when no Glance widgets are placed. `BulbousWidgetReceiver.onEnabled/onDisabled` start/stop the listener as widgets are added/removed. `BulbousApplication` keeps its startup call (covers process restart with widgets already placed) — it now no-ops when none exist.
2. **Startup widget refresh awaits the flow.** Replace the 200ms busy-poll loop in `BulbousApplication` with `withTimeoutOrNull(5000) { repository.bulbs.first { it.isNotEmpty() } }`, and skip the whole block when no widgets are placed.
3. **JVM storage I/O off the AWT dispatcher.** All `FileBulbStorage` read/write/delete bodies wrapped in `withContext(Dispatchers.IO)` — desktop first frame no longer blocks on `readText()`.
4. **SharedPreferences `apply()` instead of synchronous `commit`.** Writes are already debounced upstream; synchronous disk commit per write buys nothing.
5. **`MainActivity.instance` → `WeakReference`.** Public `instance` getter kept so `Platform.android.kt` is untouched.
6. **Drop `CHANGE_WIFI_MULTICAST_STATE`.** No `MulticastLock` is ever acquired; UDP broadcast discovery does not need it.
7. **Tray menu rebuild only on relevant change.** Map `homeFilteredBulbs` to a minimal `TrayBulbEntry(mac, name, state, dimming)` list with `distinctUntilChanged()` — rssi/ip churn from discovery no longer rebuilds the whole AWT menu.

### Files to Modify

| File | Changes |
|------|---------|
| `widget/WidgetUpdater.kt` | `hasWidgets()`, gate in `startListening()` |
| `widget/BulbousWidgetReceiver.kt` | `onEnabled`/`onDisabled` lifecycle hooks |
| `BulbousApplication.kt` | flow-await startup refresh, widget-existence gate |
| `repository/core/FileBulbStorage.kt` (jvm) | `withContext(Dispatchers.IO)` on all I/O |
| `repository/core/BulbStorage.android.kt` | `commit = true` → default `apply()` |
| `MainActivity.kt` | WeakReference instance holder |
| `AndroidManifest.xml` | remove multicast permission |
| `BulbousTray.kt` (jvm) | distinct minimal menu model |

### Tests

Existing `jvmTest` suite as regression gate (66 tests). No new unit surface — changes are platform lifecycle wiring (Android manifest/receiver/activity) and dispatcher hygiene not reachable from commonTest; acceptance validated by compile + suite + code review.
