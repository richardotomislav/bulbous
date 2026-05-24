# Research: WiZ Bulb Controller Implementation

## Summary

The WiZ smart bulb protocol uses **UDP ports 38899 (commands) and 38900 (push updates)** with a **JSON-RPC-style message format**. The protocol is well-documented in open-source implementations like pywizlight. For Kotlin Compose Multiplatform, use **expect/actual** for platform-specific UDP sockets, with Java's `DatagramSocket` serving both Android and Desktop (JVM) targets. Android integration requires **TileService** (Quick Settings), **ControlsProviderService** (Device Controls, API 30+), and **Glance** (modern widgets). Compose Desktop provides a **Tray composable** for system tray integration. On **Windows with multiple NICs**, broadcast must enumerate all `NetworkInterface` instances and send to each subnet's broadcast address, as 255.255.255.255 only uses the default route.

---

## Findings

### 1. WiZ UDP Protocol Specification

1. **Transport & Ports**: UDP datagrams on port **38899** for commands (client → bulb) and port **38900** for push updates/heartbeats (bulb → client). No authentication required; any LAN device can control bulbs. [pywizlight](https://github.com/sbidy/pywizlight) [wizlight Dart](https://pub.dev/packages/wizlight/versions/2.0.0) [wiz-lights-rs](https://github.com/jorgeajimenezl/wiz-lights-rs)

2. **Message Format**: JSON objects with `method` (string), optional `id` (int), and `params` (object). Responses include `result` or `error`. Example: `{"method":"setPilot","params":{"state":true,"dimming":50}}`. [pywizlight/bulb.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py) [sathreddy/wiz](https://github.com/sathreddy/wiz)

3. **Core Methods**:
   - **Get**: `getPilot` (state), `getSystemConfig` (hardware), `getDevInfo` (MAC/firmware), `getUserConfig`, `getWifiConfig`
   - **Set**: `setPilot` (primary control), `registration` (discovery), `pulse`, `reboot`, `reset`
   - **Sync** (bulb → client): `syncPilot`, `syncUserConfig`, `syncSystemConfig`, `syncSchdPset`
   [pywizlight](https://github.com/sbidy/pywizlight) [sathreddy/wiz](https://github.com/sathreddy/wiz)

4. **`setPilot` Parameters**: `state` (bool), `r/g/b` (0-255), `c` (cool white, 0-255), `w` (warm white, 0-255), `dimming` (10-100%), `temp` (2200-6500K), `sceneId` (1-35), `speed` (20-200%), `schdPsetId`. [pywizlight/bulb.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py) [wizlight Dart](https://pub.dev/packages/wizlight/versions/2.0.0)

5. **Discovery**: Broadcast `registration` or `getPilot` to `255.255.255.255:38899`. Bulbs respond with their MAC, IP, and state. [pywizlight](https://github.com/sbidy/pywizlight) [myselfshravan/wiz-hack](https://github.com/myselfshravan/wiz-hack)

6. **Retry Logic**: UDP is lossy. Recommended: **3-6 attempts** with **progressive backoff** (e.g., 0s, 0.75s, 2.25s, 5.25s). Timeout: **2-13 seconds**. [sjhorn/wizlight](https://github.com/sjhorn/wizlight) [wiz-lights-rs](https://github.com/jorgeajimenezl/wiz-lights-rs)

7. **Scene IDs**: 1-35 map to predefined scenes (Ocean, Romance, Sunset, etc.). Mapping varies by firmware; cross-reference with [pywizlight/scenes.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py). [pywizlight](https://github.com/sbidy/pywizlight)

---

### 2. Kotlin Compose Multiplatform: Shared Networking

1. **Architecture Pattern**: Use **expect/actual** for platform-specific implementations. Two viable approaches:
   - **Pattern A**: `expect class UdpSocket` in `commonMain`, `actual` implementations in `androidMain`/`desktopMain`
   - **Pattern B**: Define an **interface** in `commonMain`, provide platform-specific implementations via DI or service locator
   [Kotlin Multiplatform Docs](https://kotlinlang.org/docs/multiplatform/multiplatform-upgrade-app.html) [Medium: Production-Grade Network Layer (2026)](https://medium.com/@mr.califer/building-a-production-grade-network-connectivity-layer-in-kotlin-multiplatform-the-complete-guide-5dfb3213d45f)

2. **Library Options**:
   - **Java stdlib**: `java.net.DatagramSocket` works for both Android and Desktop (JVM targets)
   - **Ktor Network**: Provides async `UDPSocketBuilder` and cross-platform abstractions, but experimental for native targets. For JVM/Android, it wraps stdlib. [Ktor Network API](https://api.ktor.io/ktor-network/io.ktor.network.sockets/index.html)
   - **kmnkt**: Kotlin Multiplatform socket library supporting UDP/TCP/MQTT for Android and JVM. [xuankaicat/kmnkt](https://github.com/xuankaicat/kmnkt)

3. **Best Practices**:
   - Run all network I/O on `Dispatchers.IO` (critical for Android to avoid `NetworkOnMainThreadException`)
   - Throttle rapid UI updates (e.g., brightness sliders) with **100-200ms debounce**
   - Use `kotlinx-serialization-json` for JSON parsing in shared code
   - Consider a **repository pattern** with `StateFlow` for bulb state management
   [Kotlin Multiplatform Docs](https://kotlinlang.org/docs/multiplatform/multiplatform-upgrade-app.html) [Nocloud example](https://github.com/sowenzhang/Nocloud)

---

### 3. Platform-Specific UDP Socket Implementations

1. **Android**: Use `java.net.DatagramSocket`. No special permissions beyond `INTERNET`. For multicast discovery, request `CHANGE_WIFI_MULTICAST_STATE`. [Android Permissions](https://developer.android.com/develop/ui/views/quicksettings-tiles)

2. **Desktop (JVM/Windows)**: Use `java.net.DatagramSocket`. Same API as Android. For **multi-NIC broadcast**, enumerate all `NetworkInterface` instances. [Java NetworkInterface Docs](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/NetworkInterface.html)

3. **Shared Implementation**: Since both Android and Desktop use JVM, a **single `actual` implementation** using `java.net.DatagramSocket` can serve both targets. Only separate implementations are needed for native targets (iOS, macOS, etc.). [StackOverflow: UDP in KMM](https://stackoverflow.com/questions/77672954/udp-socket-in-native-kotlin-multiplatform)

---

### 4. Android Integration Patterns

#### 4.1 Quick Settings Tile (`TileService`)
- **Purpose**: Toggle bulbs directly from the notification shade
- **API Level**: 24+ (Android 7.0+)
- **Implementation**: Extend `TileService`, override `onStartListening()` (update tile state), `onClick()` (toggle bulb on background thread)
- **Manifest**: Declare service with `android.permission.BIND_QUICK_SETTINGS_TILE` permission and `QS_TILE` intent filter
- **States**: `Tile.STATE_ACTIVE` (on), `STATE_INACTIVE` (off), `STATE_UNAVAILABLE` (unreachable)
- **Prompt User**: Use `StatusBarManager.requestAddTileService()` (API 33+)
  [Android TileService Docs](https://developer.android.com/develop/ui/views/quicksettings-tiles) [TileService API Reference](https://developer.android.com/reference/android/service/quicksettings/TileService)

#### 4.2 Device Controls (`ControlsProviderService`)
- **Purpose**: Expose bulbs in Android 11+ power menu device controls panel
- **API Level**: 30+ (Android 11+)
- **Implementation**: Extend `ControlsProviderService`, implement:
  - `createPublisherForAllAvailable()`: Return all bulbs as stateless `Control` objects
  - `createPublisherFor()`: Return stateful controls with current state
  - `performControlAction()`: Handle toggle/brightness changes
- **Control Templates**: `ToggleTemplate` (on/off), `RangeTemplate` (brightness slider, min=10, max=100, step=1), `ToggleRangeTemplate` (combined)
- **Manifest**: Declare service with `android.permission.BIND_CONTROLS` permission
  [Android Device Controls Docs](https://developer.android.com/develop/ui/views/device-control) [ControlsProviderService API](https://developer.android.com/reference/android/service/controls/ControlsProviderService)

#### 4.3 App Widgets (Glance)
- **Purpose**: Persistent home-screen widgets with per-bulb controls
- **Modern Approach**: Use **Jetpack Glance** (Compose-based widgets) instead of legacy `AppWidgetProvider` + `RemoteViews`
- **API Level**: Works on API 26+ (Glance widgets)
- **Implementation**: Extend `GlanceAppWidget`, provide Compose UI in `provideGlance()`. Use `actionRunCallback` for interactive elements.
- **Manifest**: Declare receiver with `android.appwidget.provider` metadata
- **Limitations**: Glance uses a subset of Compose composables due to `RemoteViews` restrictions
  [Create App Widget with Glance](https://developer.android.com/develop/ui/compose/glance/create-app-widget) [Glance Docs](https://developer.android.com/develop/ui/compose/glance)

---

### 5. Compose Desktop System Tray Integration

1. **Tray Composable**: Use `androidx.compose.ui.window.Tray` from Compose Multiplatform
   - Provide a `Painter` for the tray icon (resource or custom)
   - Define a menu with `Item`, `CheckboxItem`, `Separator`, `Menu` (sub-menus)
   - Access via `TrayState` for dynamic updates
   [JetBrains Tutorial](https://github.com/JetBrains/compose-multiplatform/blob/fa11a1b7/tutorials/Tray_Notifications_MenuBar_new/README.md) [Kotlin Docs](https://kotlinlang.org/docs/multiplatform/compose-desktop-components.html)

2. **Notifications**: `TrayState.sendNotification()` supports three types:
   - `notify`: Simple notification
   - `warn`: Warning notification
   - `error`: Error notification
   [JetBrains Tutorial](https://github.com/JetBrains/compose-multiplatform/blob/fa11a1b7/tutorials/Tray_Notifications_MenuBar_new/README.md)

3. **Tray-Only Mode**: App can run with only a tray icon (no window). Hide window on close request instead of exiting.

4. **Limitations & Known Issues**:
   - Limited styling options for tray menu
   - CJK font rendering issues on Windows
   - HiDPI scaling issues on Windows
   - Tray icon/menu doesn't update while menu is open
   [Issue #3684](https://github.com/JetBrains/compose-multiplatform/issues/3684) [Issue #1679](https://github.com/JetBrains/compose-multiplatform/issues/1679)

---

### 6. Multi-NIC Broadcast Considerations (Windows)

1. **The Problem**: On Windows, sending to `255.255.255.255` only uses the **default route**. Bulbs on other NICs/subnets won't receive the broadcast.

2. **The Solution**: Enumerate all `NetworkInterface` instances and broadcast to each subnet's broadcast address:
   ```kotlin
   NetworkInterface.getNetworkInterfaces()?.forEach { nic ->
       nic.interfaceAddresses.forEach { addr ->
           val broadcast = addr.broadcast ?: return@forEach
           socket.send(DatagramPacket(data, data.size, broadcast, 38899))
       }
   }
   ```
   [Java NetworkInterface Docs](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/NetworkInterface.html) [Baeldung: Broadcast in Java](https://www.baeldung.com/java-broadcast-multicast)

3. **Edge Cases**:
   - Skip interfaces without a broadcast address (e.g., loopback, point-to-point)
   - Handle `SocketException` when interfaces change
   - Consider IPv6 link-local addresses if needed
   - On Linux/macOS, `255.255.255.255` typically works across all interfaces

---

## Sources

### Kept (Authoritative & Recent)
- **pywizlight** (GitHub) — Canonical reverse-engineered WiZ protocol reference with complete method and parameter documentation. [Link](https://github.com/sbidy/pywizlight)
- **pywizlight/bulb.py** — Implementation details for ports, message format, and setPilot parameters. [Link](https://github.com/sbidy/pywizlight/blob/master/pywizlight/bulb.py)
- **wizlight Dart package** — Confirms protocol details: UDP ports 38899/38900, JSON format, retry logic. [Link](https://pub.dev/packages/wizlight/versions/2.0.0)
- **wiz-lights-rs** — Rust implementation confirming protocol constants and retry strategy. [Link](https://github.com/jorgeajimenezl/wiz-lights-rs)
- **Kotlin Multiplatform Documentation** — Official guide on sharing networking code. [Link](https://kotlinlang.org/docs/multiplatform/multiplatform-upgrade-app.html)
- **Medium: Production-Grade Network Layer (2026)** — expect/actual patterns for KMP networking. [Link](https://medium.com/@mr.califer/building-a-production-grade-network-connectivity-layer-in-kotlin-multiplatform-the-complete-guide-5dfb3213d45f)
- **Ktor Network API** — Cross-platform socket abstractions. [Link](https://api.ktor.io/ktor-network/io.ktor.network.sockets/index.html)
- **kmnkt** — Kotlin Multiplatform socket library for UDP/TCP/MQTT. [Link](https://github.com/xuankaicat/kmnkt)
- **Android TileService Docs** — Official guide for Quick Settings tiles. [Link](https://developer.android.com/develop/ui/views/quicksettings-tiles)
- **Android ControlsProviderService Docs** — Official guide for Device Controls. [Link](https://developer.android.com/develop/ui/views/device-control)
- **Android Glance Docs** — Modern Compose-based widgets. [Link](https://developer.android.com/develop/ui/compose/glance)
- **JetBrains Compose Desktop Tray Tutorial** — Official tutorial for system tray integration. [Link](https://github.com/JetBrains/compose-multiplatform/blob/fa11a1b7/tutorials/Tray_Notifications_MenuBar_new/README.md)
- **JetBrains Compose Desktop Components Docs** — Official desktop-only API documentation. [Link](https://kotlinlang.org/docs/multiplatform/compose-desktop-components.html)
- **Java NetworkInterface (JDK 25)** — Official docs for multi-NIC enumeration. [Link](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/NetworkInterface.html)
- **Baeldung: Broadcasting in Java** — Practical guide for UDP broadcast across NICs. [Link](https://www.baeldung.com/java-broadcast-multicast)

### Dropped (Redundant/Off-Topic)
- Wear OS tile documentation — Focused on wearables, not relevant to phone/desktop
- Legacy AppWidgetProvider docs — Superseded by Glance for new projects
- PHP/Python implementations — Less relevant than pywizlight for our use case
- Generic StackOverflow discussions without concrete code

---

## Gaps & Clarification Questions

1. **Protocol Authentication**: Some sources mention "Allow local communication" must be enabled in the official WiZ app (Settings → Security). Is this a **hard requirement** for the UDP protocol to work, or just for discovery? **Impact**: User onboarding step.

2. **KMP Target Scope**: Should the shared module target **only Android + Desktop (JVM)**, or also include **native targets** (iOS/macOS)? **Impact**: Determines whether we need Ktor Network/kmnkt (for native) or can use pure Java stdlib (JVM-only).

3. **Android Minimum SDK**: Device Controls require API 30+. Should the app **require API 30+** (dropping older devices) or implement **fallback behavior** (e.g., hide Device Controls on <30)? **Impact**: Manifest configuration and feature gating.

4. **Tray Icon Behavior**: Should the Desktop app run **tray-only** (no window) or show a **main window + tray**? **Impact**: UX design and window management logic.

5. **Multi-NIC Strategy**: Should Windows broadcast **only on active NICs** (with IP addresses) or **all NICs** (including virtual adapters)? **Impact**: Performance and discovery reliability.

---

## Recommendations

1. **Protocol**: Base implementation on **pywizlight** as the authoritative source. Use ports **38899/38900**, JSON format, and the documented methods/parameters.

2. **Networking**: Use **expect/actual** with `java.net.DatagramSocket` for both Android and Desktop (JVM-only targets). This avoids external dependencies.

3. **Android Integration**: Implement **TileService** (API 24+) and **Glance widgets** (API 26+). Make **ControlsProviderService** optional (API 30+).

4. **Desktop Integration**: Use Compose Desktop's **Tray composable** with a per-bulb checkbox menu. Support tray-only mode.

5. **Multi-NIC**: Enumerate all `NetworkInterface` instances on Windows and broadcast to each subnet's broadcast address.
