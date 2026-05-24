---
id: repository-initialization-lock
title: Implement repository initialization lock and wait mechanism
intent: fix-service-startup-stale-status
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-24T11:20:00Z
run_id: run-wiz-v3-jetpackcompose-017
completed_at: 2026-05-24T11:23:20.062Z
---

# Work Item: Implement repository initialization lock and wait mechanism

## Description

Add an initialization state flow and a suspending wait function to `BulbRepository` to allow platform integrations (like Android background services) to wait until the repository has loaded settings and bulbs from persistence before querying the state.

## Acceptance Criteria

- [ ] Add `val isInitialized: StateFlow<Boolean>` to `BulbRepository`.
- [ ] Add `suspend fun awaitInitialization()` to `BulbRepository` which suspends until `isInitialized` emits `true`.
- [ ] Set `isInitialized` to `true` at the end of `loadPersistedBulbs()`.
- [ ] If `persistence` is null in the constructor, immediately set `isInitialized` to `true`.
- [ ] Verify that all existing unit tests and compilation pass.

## Technical Notes

- Use `MutableStateFlow(false)` for internal tracking.
- `awaitInitialization` can use `isInitialized.first { it }`.
- Ensure no emojis are used in the codebase.
