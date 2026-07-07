---
run: run-wiz-v3-jetpackcompose-027
work_item: logging-overhead-cleanup, android-lifecycle-polish
intent: codebase-optimization-sweep
generated: 2026-07-07T11:22:00Z
mode: autopilot (batch, 2 items)
---

# Implementation Walkthrough: Logging Overhead Cleanup + Android/JVM Lifecycle Polish

## Summary

First execution run of the Codebase Optimization Sweep intent (52-finding audit). Two autopilot items landed:

1. **logging-overhead-cleanup** — debug-grade logging is now opt-in at runtime. Release builds no longer pay for memory-buffer bookkeeping (coroutine + mutex + 1000-entry list per log call), verbose/debug string interpolation on hot paths, or silently failing external-storage file writes. Debug builds keep full observability (memory buffer + V/D levels enabled at startup when `FLAG_DEBUGGABLE`; desktop via `-DenableLogServer=true` / `-DdebugLogs=true`).
2. **android-lifecycle-polish** — the process-wide widget-refresh subscription now exists only while widgets are placed; app startup awaits the repository flow instead of busy-polling every 200 ms; JVM desktop no longer blocks its first frame on storage file reads; SharedPreferences writes are async; the static Activity reference is weak; an unused manifest permission is gone; the desktop tray menu rebuilds only when name/state/dimming actually change.

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Memory buffer gating | Off by default, enabled by debug entry points | Zero hot-path cost in release; the only consumers (HttpLogServer, log viewer) exist solely in debug contexts |
| Release log export | `getLogsForExport` reads the file sink (`logToFile = true`) | Memory buffer is off in release; the internal-storage file log (W/E/I rare events) becomes the export source |
| Android file sink | Internal `filesDir/logs/` + 5 MB rotation, resolver not `lazy` | External storage writes failed silently on API 29+; non-lazy resolver avoids caching null when a logger is constructed before `Application.onCreate` |
| V/D gate location | Inside `logMessage`, before all string building | Gating at the call level would need 100+ call-site edits; gating pre-interpolation captures the allocation win |
| `apply()` vs `commit` | `apply()` | Writes already debounced 1000 ms upstream — an equal-or-larger loss window pre-exists; data is a re-discoverable cache |
| Widget listener lifecycle | `hasWidgets()` gate + receiver `onEnabled`/`onDisabled` + post-reset re-check | Kills the always-on repository subscription; re-check closes the lost-wakeup race the reviewer found |

## Files Changed

### Created

| File | Purpose |
|------|---------|
| `commonTest/.../util/MemoryLogStorageTest.kt` | 5 tests: disabled-by-default no-op, enable/add/getAll round trip, disable clears, LogConfig default |

### Modified

| File | Changes |
|------|---------|
| `commonMain/.../util/AppLogger.kt` | `MemoryLogStorage.enabled = false` default (`@Volatile`), `add()` early-return before formatting/tryEmit, new `LogConfig` object |
| `androidMain/.../util/AppLogger.android.kt` | V/D gate pre-interpolation; file sink → internal storage with rotation; `appContext` companion holder |
| `jvmMain/.../util/AppLogger.jvm.kt` | V/D gate pre-interpolation |
| `androidMain/.../widget/WidgetUpdater.kt` | `hasWidgets()`, gated `startListening()` with race re-check, hoisted logger, per-emission logs removed |
| `androidMain/.../widget/BulbousWidgetReceiver.kt` | `onEnabled`/`onDisabled` start/stop the listener |
| `androidMain/.../BulbousApplication.kt` | Sets `AppLogger.appContext`; debug enables; busy-poll → `withTimeoutOrNull { bulbs.first { it.isNotEmpty() } }`; widget-existence gate |
| `jvmMain/.../main.kt` | Debug-logging opt-in flags |
| `commonMain/.../viewmodel/BulbViewModel.kt` | Export reader includes file sink |
| `jvmMain/.../repository/core/FileBulbStorage.kt` | All I/O on `Dispatchers.IO` (desktop first-frame fix) |
| `androidMain/.../repository/core/BulbStorage.android.kt` | `commit = true` → `apply()` (3 sites) |
| `androidMain/.../MainActivity.kt` | `WeakReference` instance holder, getter API preserved |
| `androidMain/AndroidManifest.xml` | Removed `CHANGE_WIFI_MULTICAST_STATE` (no `MulticastLock` anywhere in code) |
| `jvmMain/.../BulbousTray.kt` | `TrayBulbEntry` minimal projection + `distinctUntilChanged`, initial seeded from current value |

## Validation

- `:composeApp:compileDebugKotlin` + `:composeApp:jvmTest`: BUILD SUCCESSFUL, **66/66 tests** (61 existing + 5 new), re-run after each round of review fixes.
- Code review (cavecrew-reviewer, both items): 9 findings — 6 fixed (volatile flags, lazy-null file sink, listener race, tray flash), 3 accepted/no-change with rationale (see review-report.md).

## Manual Verification Pending

- **On-device Android check** (debug APK): discovery still finds bulbs after multicast-permission removal (expected fine — UDP broadcast ≠ multicast, and no `MulticastLock` was ever acquired); widget updates when placed; log export produces file-log content in release.
- Desktop smoke run: tray menu populates, no startup regression.

## Next

Remaining sweep items, in order: `optimize-refresh-economics` (confirm), `network-flow-allocation-hygiene` (confirm), `colorwheel-rasterization` (confirm), `compose-recomposition-sweep` (confirm), `enable-release-minification` (validate — needs design doc), `baseline-profile-setup` (confirm).
