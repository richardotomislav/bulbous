---
id: reactive-controls-stabilization
title: Stabilize Reactive Device Controls
intent: android-native-stack-audit
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-05-15T18:47:25Z
run_id: run-wiz-v3-jetpackcompose-008
completed_at: 2026-05-15T18:51:26.147Z
---

# Work Item: Stabilize Reactive Device Controls

## Description

Refactor and stabilize the `BulbousControlsService` and its `FlowAdapters` to ensure strict compliance with Reactive Streams and efficient resource usage.

## Acceptance Criteria

- [ ] `FlowAdapters.toFlowPublisher` refactored to prevent potential CoroutineScope leaks.
- [ ] `createPublisherFor` properly handles subscription/unsubscription without leaving orphaned collectors.
- [ ] Optimistic updates from the repository are validated to reflect immediately in the Power Menu controls.
- [ ] Error handling in `performControlAction` ensures the UI reflects failure if a command times out.

## Technical Notes

- `ControlsProviderService` expects `java.util.concurrent.Flow.Publisher`.
- Use `SupervisorJob` to ensure failure in one subscriber doesn't affect others.

## Dependencies

(none)
