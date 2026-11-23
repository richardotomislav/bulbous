# Lessons from previous implementations

Regressions that already happened once, from the earlier Flutter-based WiZ app and later audits.
They must not come back. Referenced from [AGENTS.md](../AGENTS.md) §7.

| Issue | Root Cause | Fix in place |
|-------|-----------|--------------|
| Windows discovery failure | Broadcasting only on default NIC | Broadcast on ALL `NetworkInterface` addresses (`UdpSocketPool.jvm.kt`) |
| Android slider crashes | Network calls on main thread | `Dispatchers.IO` + 100ms debounce everywhere |
| Single-bulb limitation | Hardcoded single-bulb state | `List<WizBulb>` keyed by MAC from the start |
| UDP cross-talk | Concurrent responses misattributed | Request/response `id` validation in protocol core |
| Coroutine leaks | Scopes never cancelled | `close()` propagation across repository/persistence/protocol; per-subscription jobs cancelled in Controls service |
| ColorWheel drag jank | ~1480 HSV computations per drag frame | Rasterized once per size via `drawWithCache` + `ImageBitmap` |
| Stale platform surfaces | Reading repository before init | `awaitReady()` gate in tile/controls/widget |
| Widget lagging every other surface | Subscribing to `repository.bulbs` only, and a `hasWidgets()` check that could kill the subscription for the process lifetime | `WidgetUpdater` subscribes to the facade's visible set (covers settings/home/order) and re-arms on failure |
| Widget rows cut off at the widget's edge | Fixed row counts from width/height thresholds instead of the size the launcher supplied | `widgetLayoutPlan` renders only whole rows (`WidgetLayoutPlanTest`) |
| Localized frames render `%s` | CMP substitutes only positional placeholders (`%1$s`) | `ResourceLintTest` fails on bare `%s`/`%d` in string resources |
| Dark-mode text invisible (black on near-black) | `Text` with no `color`, outside any `Surface`, falls back to Compose's `LocalContentColor` default `Color.Black`; the app's root is a bare Box, so nothing ever overrode it | `BulbousTheme` publishes `LocalContentColor` from the active scheme (`ThemeContentColorTest`); dialog colours derive from the scheme, never `isSystemInDarkTheme()` |
| "Bulb not responding" notice for every bulb ~10 min after backgrounding | A read the app could not perform was read as the bulb being down: Android 17 refuses a background local-network send (`EPERM`, #33), and a phone on mobile data or another Wi-Fi cannot reach the home LAN at all. Those marks fed the offline watch (#26), which then reported every bulb | `BulbReachability`: only an unanswered request (`WizError.NoAnswerError`) on a network this phone shares with the bulb counts as an outage; anything else keeps the bulb's last known state (`BulbReachabilityTest`, `OfflineNoticeTest`) |
