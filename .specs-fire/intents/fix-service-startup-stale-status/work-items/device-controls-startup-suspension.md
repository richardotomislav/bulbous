---
id: device-controls-startup-suspension
title: Update Device Controls to await repository initialization
intent: fix-service-startup-stale-status
complexity: medium
mode: confirm
status: completed
depends_on:
  - repository-initialization-lock
created: 2026-05-24T11:20:00Z
run_id: run-wiz-v3-jetpackcompose-017
completed_at: 2026-05-24T11:25:07.478Z
---

# Work Item: Update Device Controls to await repository initialization

## Description

Modify the `BulbousControlsService` publishers (`createPublisherFor` and `createPublisherForAllAvailable`) to call `repository.awaitInitialization()` before fetching/emitting any bulb or control objects. This prevents Android from receiving an empty list of controls when the app is launched in the background.

## Acceptance Criteria

- [ ] Call `repository.awaitInitialization()` inside `flow { ... }` of `createPublisherFor`.
- [ ] Call `repository.awaitInitialization()` inside `flow { ... }` of `createPublisherForAllAvailable`.
- [ ] Verify that controls populate successfully and dynamically when queried after app process death.

## Technical Notes

- The code block inside `flow { ... }` is a suspending block, making it easy to call `repository.awaitInitialization()`.
- Ensure no emojis are used in the codebase.
