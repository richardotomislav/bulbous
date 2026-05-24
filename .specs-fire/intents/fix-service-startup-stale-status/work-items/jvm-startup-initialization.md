---
id: jvm-startup-initialization
title: Ensure JVM application triggers initialization on startup
intent: fix-service-startup-stale-status
complexity: low
mode: autopilot
status: completed
depends_on:
  - repository-initialization-lock
created: 2026-05-24T11:20:00Z
run_id: run-wiz-v3-jetpackcompose-017
completed_at: 2026-05-24T11:27:57.735Z
---

# Work Item: Ensure JVM application triggers initialization on startup

## Description

Since the JVM desktop entry point (`jvmMain/main.kt`) passes an externally-created repository to `BulbViewModel`, it does not trigger `loadPersistedBulbs()` automatically. Add a `LaunchedEffect` in `main.kt` to call `repository.loadPersistedBulbs()` on startup so the JVM app loads its settings and bulbs correctly, and updates the repository's initialization flag to true.

## Acceptance Criteria

- [ ] Add a `LaunchedEffect` in `jvmMain/main.kt` keying on `repository`.
- [ ] Call `repository.loadPersistedBulbs()` inside the `LaunchedEffect`.
- [ ] Verify that the desktop app compiles and runs successfully on Windows.

## Technical Notes

- Call the function inside a standard coroutine scope in `LaunchedEffect`.
- Ensure no emojis are used in the codebase.
