---
id: android-lifecycle-polish
title: Android/JVM lifecycle and startup polish
intent: codebase-optimization-sweep
complexity: low
mode: autopilot
status: completed
depends_on:
  - logging-overhead-cleanup
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-027
completed_at: 2026-07-07T11:20:05.690Z
---

# Work Item: Android/JVM lifecycle and startup polish

## Description

Small verified lifecycle/startup fixes across Android and JVM desktop.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `widget/WidgetUpdater.kt:41` + `BulbousApplication.kt:49` | MED | Process-wide subscription to `repository.bulbs`+`isScanning` for entire process life, unconditional on widget existence; queries `GlanceAppWidgetManager` on every bulb change while backgrounded | Subscribe only when `getGlanceIds()` non-empty, or drive from widget `onEnabled/onDisabled` |
| `repository/core/FileBulbStorage.kt:50,103` (JVM) | MED | `suspend` load/save do blocking `readText()`/`writeText()` without `withContext(Dispatchers.IO)`; JVM `initializeApp` runs in `LaunchedEffect` on AWT dispatcher → startup file reads block first desktop frame | Wrap file I/O in `withContext(Dispatchers.IO)` |
| `BulbousApplication.kt:53-89` | LOW | Startup coroutine busy-polls `repository.bulbs.value` every 200ms up to 5s for first widget refresh | `withTimeoutOrNull(5000) { repository.bulbs.first { it.isNotEmpty() } }` |
| `repository/core/BulbStorage.android.kt:91,100,122` | LOW | `prefs.edit(commit = true)` synchronous commit on each debounced write | `apply()` unless process-death durability required |
| `MainActivity.kt:21,60` | LOW | `companion object { var instance: MainActivity? }` static Activity ref (read by `Platform.android.kt:37`) — leak risk | `WeakReference` or route via Application/registered callback |
| `AndroidManifest.xml:7` | LOW | `CHANGE_WIFI_MULTICAST_STATE` declared; no `MulticastLock` ever acquired | Remove permission (UDP broadcast discovery doesn't need it) |
| `BulbousTray.kt:31,44` (JVM) | LOW | Tray menu rebuilds all `CheckboxItem`s + per-bulb `stringResource` lookups on every `homeFilteredBulbs` emission | `distinctUntilChanged` (+ optional debounce) before menu rebuild |

## Acceptance Criteria

- [ ] Widget flow subscription inactive when no widgets placed; activates/deactivates with widget lifecycle
- [ ] JVM storage I/O on `Dispatchers.IO`; desktop first frame no longer blocked by file reads
- [ ] Startup widget refresh awaits flow instead of polling
- [ ] SharedPreferences writes use `apply()`
- [ ] No strong static Activity reference
- [ ] Multicast permission removed; discovery still works on device
- [ ] Tray menu rebuilds only on actual bulb-list change
- [ ] Existing tests pass

## Technical Notes

Widget-lifecycle gating: `GlanceAppWidgetReceiver.onEnabled/onDisabled` can flip a flag the Application collector checks — keep it simple, avoid a new service. Verify discovery on physical device after removing multicast permission (broadcast ≠ multicast; audit confirmed no `MulticastLock` usage).

## Dependencies

- logging-overhead-cleanup (WidgetUpdater touched by both; serialize)
