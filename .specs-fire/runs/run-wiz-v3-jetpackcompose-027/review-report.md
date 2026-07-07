# Code Review Report — run-wiz-v3-jetpackcompose-027

## Work Item: logging-overhead-cleanup

Reviewer: cavecrew-reviewer subagent (diff-scoped to the 8 files touched by this work item).

### Findings and Resolutions

| # | Location | Severity | Finding | Resolution |
|---|----------|----------|---------|------------|
| 1 | `AppLogger.kt` (MemoryLogStorage.enabled) | risk | Non-volatile flag read/written across threads (enable() vs add()) — visibility race | FIXED: `@Volatile` (kotlin.concurrent.Volatile) |
| 2 | `AppLogger.kt` (isEnabled) | risk | Same visibility concern on reader | FIXED: covered by #1 |
| 3 | `AppLogger.kt` (LogConfig.debugLoggingEnabled) | nit | Hot-path read of non-volatile set-once flag | FIXED: `@Volatile` |
| 4 | `AppLogger.android.kt` (logFile lazy) | risk | `by lazy` caches null forever if a logger is constructed before `BulbousApplication.onCreate` sets `appContext` | FIXED: replaced lazy with `logFileOrNull()` resolver that retries until context available, caches only on success |
| 5 | `RefreshAction` logger ordering | question | Is `AppLogger("App", true)` in widget actions guaranteed after `onCreate`? | Verified: widget actions are user-triggered, always after Application.onCreate; and fix #4 makes ordering irrelevant anyway |

### Post-fix Validation

- `:composeApp:compileDebugKotlin` + `:composeApp:jvmTest` re-run after fixes: BUILD SUCCESSFUL, 66/66 tests pass.

---

## Work Item: android-lifecycle-polish

Reviewer: cavecrew-reviewer subagent (diff-scoped to the 8 files touched).

### Findings and Resolutions

| # | Location | Severity | Finding | Resolution |
|---|----------|----------|---------|------------|
| 1 | `WidgetUpdater.startListening` | bug | Race: flag set true before async `hasWidgets()`; concurrent `onEnabled` returns early, then flag resets — listener believed active but off | FIXED: after resetting the flag, re-check `hasWidgets()` and restart — closes the lost-wakeup window |
| 2 | `BulbStorage.android.kt` (apply vs commit) | bug (flagged) | `apply()` async flush could lose writes on process death | ACCEPTED tradeoff: writes already debounced 1000ms upstream, so a same-order loss window pre-exists; data is a re-discoverable cache. Work item explicitly called for `apply()` |
| 3 | `BulbousTray` initial value | risk | `collectAsState(initial = emptyList())` flashes empty menu | FIXED: initial seeded from `homeFilteredBulbs.value` via shared `toTrayEntries()` |
| 4 | `MainActivity` WeakReference | risk | Instance could clear mid-export | NO CHANGE: `exportLogs` is invoked synchronously from the live activity's own UI; post-destroy clearing is the intended fix for the leak |
| 5 | `BulbousApplication` gate advisory | note | Widget removable between `hasWidgets()` and refresh | NO CHANGE: `refreshAllWidgets` iterates the live id list; empty list is a no-op |

### Post-fix Validation

- `:composeApp:compileDebugKotlin` + `:composeApp:jvmTest` re-run: BUILD SUCCESSFUL, 66/66.
