---
id: viewmodel-slimdown
title: Slim down BulbViewModel god object
intent: architecture-detox
complexity: medium
mode: confirm
status: pending
depends_on: [repository-decomposition]
created: 2026-07-05T12:00:00Z
---

# Work Item: Slim down BulbViewModel god object

## Description

`BulbViewModel.kt` (879 lines) mixes bulb control, discovery/onboarding progress, homes/groups management, throttling, log export, and flash-bulb logic. Split responsibilities without changing the Compose call sites more than necessary — screens intent depends on a stable surface.

## Acceptance Criteria

- [ ] Extract `DiscoveryController` (commonMain, plain class, Koin factory): discovery start/stop, `discoveryLogs`, `currentScanningIp`, onboarding completion. BulbViewModel delegates to it (keeps same exposed StateFlows so OnboardingScreen/ScanningScreen call sites are mechanical renames at most).
- [ ] Extract `HomeGroupManager`: home CRUD, active-home switching, group CRUD. Same delegation pattern.
- [ ] `flashBulb` unsafe cast `repository.protocolCore as? WizBulbControl` (BulbViewModel.kt:799) FIXED: repository exposes a proper `flashBulb`/identify capability, or the control interface is injected; silent no-op path removed — failures surface via `_lastError` like every other operation.
- [ ] 30s periodic refresh loop uses `while (isActive)` (if not already fixed by repository-decomposition).
- [ ] BulbViewModel.kt under ~450 lines; no screen behavior changes; both platforms compile; tests green.

## Technical Notes

Do NOT split into multiple ViewModels yet — screens currently share one instance via App.kt; splitting ownership would ripple through every screen right before the redesign intent rewrites them. Delegation-with-stable-facade is deliberate: the redesign intent may later bind screens to the extracted controllers directly.

## Dependencies

- repository-decomposition
