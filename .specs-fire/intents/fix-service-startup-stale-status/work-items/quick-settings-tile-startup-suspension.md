---
id: quick-settings-tile-startup-suspension
title: Update Quick Settings Tile to await repository initialization
intent: fix-service-startup-stale-status
complexity: medium
mode: confirm
status: completed
depends_on:
  - repository-initialization-lock
created: 2026-05-24T11:20:00Z
run_id: run-wiz-v3-jetpackcompose-017
completed_at: 2026-05-24T11:26:42.510Z
---

# Work Item: Update Quick Settings Tile to await repository initialization

## Description

Modify the `BulbousTileService` to wait for repository initialization:
- In `onStartListening()`, wait for repository initialization inside the listening coroutine before starting state flow collection.
- In `onClick()`, run the click processing on `Dispatchers.Main` inside a coroutine that first awaits repository initialization on `Dispatchers.IO`.
- In `updateTileState()`, show a `"Loading..."` or `"Connecting..."` subtitle if the repository is not yet initialized.

## Acceptance Criteria

- [ ] Call `repository.awaitInitialization()` inside `listeningJob` in `onStartListening()`.
- [ ] Implement `onClick()` to launch a coroutine on `Dispatchers.Main` that awaits initialization before checking available bulbs and showing the dialog or toggling.
- [ ] Add checks in `updateTileState()` to show a loading status (e.g. state `STATE_INACTIVE` and subtitle `"Loading..."`) if `repository.isInitialized.value` is `false`.

## Technical Notes

- `onClick` is called on the main thread and displays UI, so we must launch on `Dispatchers.Main` and suspend for initialization on `Dispatchers.IO`.
- Ensure no emojis are used in the codebase.
