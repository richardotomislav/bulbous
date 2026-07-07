---
run: run-wiz-v3-jetpackcompose-028
work_item: optimize-refresh-economics, network-flow-allocation-hygiene, colorwheel-rasterization, compose-recomposition-sweep
intent: codebase-optimization-sweep
generated: 2026-07-07T14:25:00Z
mode: confirm (batch of 4, single combined plan approval)
---

# Implementation Walkthrough: Refresh Economics + Network Hygiene + UI Rendering

## Summary

Second run of the optimization sweep — the four confirm-mode items, executed with the orchestrator pattern: main session designed exact edits and ran all gates; cheap haiku builders applied the mechanical diffs (9 builder dispatches, 3 reviewer passes).

**Network (items 1-2).** Steady-state LAN traffic drops roughly 2-3x: the 30s refresh loop no longer touches virtual groups (whose fan-out re-refreshed members) or hidden bulbs, and `refreshBulb` sends a single `getPilot` instead of always pairing it with `getSystemConfig` — capability data is static and now fetched only while unknown. Slider drags no longer stack responsive-poll coroutines (per-mac debounce), fan-outs are semaphore-capped, quiet cycles produce zero StateFlow emissions and zero disk writes (test-proven), the rate limiter is checked before sockets/encoding, socket binds happen outside the pool mutex, JVM NIC enumeration is cached, and receive buffers are reused.

**UI (items 3-4).** The worst hotspot — ColorWheel re-rendering 40 sweep-gradient rings (~1480 HSV computations) per drag frame — now blits a size-cached ImageBitmap and draws only the selector per frame. `WizBulb` became genuinely immutable (`@Immutable` + every `var` → `val`; the clean compile proved the repository was already fully copy-on-write). CollapsingHeader repaints instead of recomposing on scroll (all collapse-fraction reads deferred to the draw phase). Glow/track/tile brushes are remembered, animated alphas moved to `graphicsLayer`, the scanning indicator stops animating after discovery, and the onboarding settings write moved out of the composition body.

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Capability marker | `moduleName == null` triggers `getSystemConfig` | Already persisted per bulb; BulbRefresher preserves it across refreshes |
| No-op detection | Full data-class equality (`finalBulb != oldBulb`) | Simple and safe; rssi jitter limits skip frequency in noisy RF but correctness is guaranteed |
| resetRateLimiter | Interface suspend; repository wrapper launches for UI | Fixes the race where bulk ops sent commands before the async clear ran, without breaking non-suspend UI callers |
| Keyed `items()` | NOT applied — deviation | Bulb/group cards render inside single Cards with dividers; lazy per-item conversion visibly splits the card (a builder tried; reverted). Stability fix delivers skipping instead |
| WizBulb mutability | var → val across all 14 fields | Reviewer flagged `@Immutable` as a lie on vars; compile+tests proved copy-on-write, so the annotation is now backed by the type system |
| ColorWheel | `drawWithCache` + `ImageBitmap` at px size | Cache re-runs only on size change; selector reads state in draw phase only |

## Files Changed (21 modified)

Network/protocol: `BulbViewModel`, `BulbousProtocol`, `BulbousProtocolCore`, `BulbRefresher`, `BulbRepository`, `DiscoveryCoordinator`, `BaseUdpSocketPool`, `UdpSocket.jvm`, `UdpSocket.android`
UI: `ColorWheel`, `BulbListScreen`, `CollapsingHeader`, `BulbCard`, `PowerSection`, `SceneTileGrid`, `BulbousSwitch`, `BulbousSlider`, `ColorSection`, `ScanningScreen`, `App`
Model: `WizBulb`
Tests: `BulbRepositoryTest` (+4), `FakeBulbousProtocol`, `FakeBulbPersistence`

## Validation

- 70/70 jvmTest green + Android compile after every item and every review-fix round.
- 3 cavecrew-reviewer passes: 11 findings — 3 fixed (volatile pair cache, WizBulb val conversion, listener-era fixes), rest accepted/false-positive with rationale (review-report.md).
- Incident: provider session limit killed 5 UI builders mid-edit; partial-edit audit caught and reverted a visual regression (group card split). Documented in review-report.

## Manual Verification Pending

- Desktop smoke run: ColorWheel visual parity (rings/selector), CollapsingHeader scroll behavior, tray menu.
- On-device: bulb list scroll, group/bulb toggles, slider drags (responsive-poll debounce feel).

## Next

Remaining sweep items: `enable-release-minification` (validate — needs design doc from Planner first), then `baseline-profile-setup` (confirm).
