---
id: logging-overhead-cleanup
title: Kill logging overhead on hot paths and in release
intent: codebase-optimization-sweep
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-07-07T00:00:00Z
run_id: run-wiz-v3-jetpackcompose-027
completed_at: 2026-07-07T11:10:16.667Z
---

# Work Item: Kill logging overhead on hot paths and in release

## Description

Logging is the dominant native-layer overhead: memory buffering always on, ungated debug interpolation on hot paths, file sink silently failing per call on API 29+.

Audit findings (verified):

| Location | Sev | Issue | Fix |
|---|---|---|---|
| `util/AppLogger.kt:81` | MED | `MemoryLogStorage.enabled = true` default → every log call in every build does `tryEmit` + coroutine launch + Mutex lock on 1000-entry list | Default `enabled=false`; `enable()` only while log viewer/export active |
| `util/AppLogger.android.kt:132` | MED | `logMessage` builds `fullTag`/`contextString` and calls `Log.d/v` unconditionally; hot paths: BulbRefresher `.d` per bulb, WidgetUpdater per emission | Gate v/d (including string building) behind debug flag |
| `widget/WidgetUpdater.kt:50,53` | MED | Debounced collector logs `.d`+`.i` via `AppLogger("WidgetUpdater", true)` (file logging) on every repository emission even with zero widgets placed — new logger + FileWriter attempt each time | Early-return before logging when `glanceIds` empty; drop per-emission logs |
| `util/AppLogger.android.kt:30,42-54` | MED | `logToFile=true` targets `getExternalStoragePublicDirectory(DOCUMENTS)` — no storage permission in manifest → fresh `FileWriter` fails silently every call on API 29+; 10 call sites pass `true` | Write to internal `filesDir` with single appending writer, or disable file sink in release |

## Acceptance Criteria

- [ ] Memory log buffer off by default; log viewer enables it on open, disables on close; export still works
- [ ] Debug/verbose logging (and its string interpolation) compiled out or flag-gated in release paths
- [ ] WidgetUpdater emission path logs nothing when no widgets placed
- [ ] File logging targets app-internal storage (or is release-disabled); no silent per-call FileWriter failures
- [ ] Debug builds retain full observability (viewer, export)

## Technical Notes

Coordinate with `enable-release-minification`: R8 `-assumenosideeffects` strips `Log.d/v` in release, but the interpolation gating here also saves debug-build hot paths and JVM desktop. Both are wanted.

## Dependencies

(none)
