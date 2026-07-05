---
id: gate-debug-log-server
title: Gate HttpLogServer behind debug flag and dedupe its HTML
intent: architecture-detox
complexity: low
mode: autopilot
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-023
completed_at: 2026-07-05T16:07:32.852Z
---

# Work Item: Gate HttpLogServer behind debug flag and dedupe its HTML

## Description

`HttpLogServer` — an unauthenticated HTTP server exposing full app logs on port 8080 — starts unconditionally in production on both platforms (`BulbousApplication.kt:107-109`, `jvmMain/main.kt:43-46`). Gate it. Its ~210-line HTML log-viewer page is also copy-pasted between the android and jvm actuals — dedupe into commonMain.

## Acceptance Criteria

- [ ] Android: server starts ONLY when the build is debuggable (`ApplicationInfo.FLAG_DEBUGGABLE` check or BuildConfig.DEBUG) AND/OR an existing settings toggle enables it. Release builds: never started.
- [ ] Desktop: server starts only behind a flag (`-DenableLogServer=true` system property or settings toggle) — default OFF.
- [ ] The embedded HTML/CSS/JS page generation moved to a single commonMain function (e.g. `LogPageHtml.kt`); platform actuals keep only ServerSocket plumbing (kills the ~200-line duplication between `HttpLogServer.android.kt` and `HttpLogServer.jvm.kt`).
- [ ] Log-export feature in Settings (if it links to the server) shows an explanatory disabled state when the server is off.
- [ ] Both platforms compile; debug build still serves logs at :8080 when enabled.

## Technical Notes

Security-motivated item: an open log server on the LAN leaks bulb IPs, home names, and network diagnostics. Also add AppLogger file-log rotation/size cap if trivially reachable in the same files (audit finding 35; `~/WiZController/wiz_controller.log` grows unbounded on desktop) — cap at ~5 MB with single rollover; skip if it balloons scope.

## Dependencies

(none)
