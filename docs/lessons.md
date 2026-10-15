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
| Localized frames render `%s` | CMP substitutes only positional placeholders (`%1$s`) | `ResourceLintTest` fails on bare `%s`/`%d` in string resources |
