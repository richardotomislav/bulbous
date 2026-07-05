---
id: viewmodel-slimdown
title: Slim down BulbViewModel god object
intent: architecture-detox
complexity: medium
mode: confirm
status: completed
depends_on:
  - repository-decomposition
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T22:51:32.371Z
---

# Work Item: Slim down BulbViewModel god object

## Description

`BulbViewModel.kt` (879 lines) mixes bulb control, discovery/onboarding progress, homes/groups management, throttling, log export, and flash-bulb logic. Split responsibilities without changing the Compose call sites more than necessary — screens intent depends on a stable surface.

## Acceptance Criteria

- [x] Extract `DiscoveryController` (commonMain, plain class): discovery start/stop, `discoveryLogs`, `currentScanningIp`, onboarding completion. BulbViewModel delegates to it (keeps same exposed StateFlows so OnboardingScreen/ScanningScreen call sites are mechanical renames at most).
- [x] Extract `HomeGroupController` (renamed from planned `HomeGroupManager` to avoid colliding with `repository/HomeGroupManager.kt`, which already existed post repository-decomposition): home CRUD, active-home switching, group CRUD. Same delegation pattern.
- [x] `flashBulb` unsafe cast `repository.protocolCore as? WizBulbControl` FIXED: added `suspend fun flashBulb(ip): Result<Unit>` to `BulbRepository` using its existing `bulbControl: WizBulbControl` collaborator (no cast); silent no-op path removed — failures surface via `_lastError` like every other operation.
- [x] 30s periodic refresh loop uses `while (isActive)` — confirmed still present from repository-decomposition, no regression.
- [x] BulbViewModel.kt under ~450 lines (808→429); no screen behavior changes (zero screen call-site edits — public surface identical); both platforms compile; tests green (55/55).

## Deviations from plan

- `DiscoveryController`/`HomeGroupController` are constructed **inline inside `BulbViewModel`**, not registered as Koin factories. They close over `viewModelScope` and the ViewModel's `_lastError`/`_selectedBulbMac` state via constructor callbacks, so Koin-managing them would add indirection without benefit — least-churn call per the work item's own "pick the least-churn correct option" guidance for `flashBulb`. `di/AppModule.kt` was not modified.

## Technical Notes

Do NOT split into multiple ViewModels yet — screens currently share one instance via App.kt; splitting ownership would ripple through every screen right before the redesign intent rewrites them. Delegation-with-stable-facade is deliberate: the redesign intent may later bind screens to the extracted controllers directly.

## Dependencies

- repository-decomposition
