# AGENTS.md — WiZ Bulb Controller (Kotlin/Compose Multiplatform)

> **Purpose**: This document is the single source of truth for any LLM or developer working on this project. It contains every technical detail needed to build, extend, and debug the application.

> **⚠️ IMPORTANT**: Always commit changes frequently with meaningful messages. Use the `dev` branch for development and merge to `master` for stable releases. Run `git add .`, `git commit -m "description"`, and `git push` regularly to track progress.

---

## 1. Project Overview

A **multi-bulb WiZ smart-light controller** targeting **Android** and **Windows (Desktop/JVM)** via **Kotlin Compose Multiplatform (CMP)**. The app controls WiZ bulbs over the **local LAN** using a reverse-engineered **UDP + JSON** protocol — no cloud dependency.

### 1.1 Target Platforms

| Platform | UI Framework | Platform-Specific Features |
|----------|-------------|---------------------------|
| Android  | Compose (Jetpack) | Quick Settings tiles, Device Controls, Home Screen widgets |
| Windows  | Compose Desktop (JVM) | System tray icon with context menu, notifications |

### 1.2 Core Requirements

- **Multi-bulb support** — discover and control N bulbs simultaneously.
- **Shared logic** — WiZ protocol, discovery, state management live in `commonMain`.
- **Android integrations** — Quick Settings `TileService`, `ControlsProviderService`, `AppWidgetProvider`.
- **Windows integration** — Compose Desktop `Tray` composable with per-bulb toggle menu items.
- **Resilient networking** — UDP retries, broadcast on all NICs (Windows multi-adapter fix), background-thread enforcement on Android.

---

## 2. Technology Stack

### 2.1 Kotlin Compose Multiplatform

Use the **Kotlin Multiplatform Wizard** or JetBrains template to scaffold the project. The canonical structure:

```
root/
├── gradle/
│   └── libs.versions.toml          # Version catalog
├── build.gradle.kts                # Root build
├── settings.gradle.kts
├── composeApp/                     # Shared KMP module
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/             # Shared code (protocol, models, ViewModels, UI)
│       ├── androidMain/            # Android-specific (Activity, Services, Manifest)
│       └── desktopMain/            # Desktop JVM entry point (main(), Tray)
└── ... (optional :core, :feature modules)
```

### 2.2 Key Dependencies

| Dependency | Purpose | Source Set |
|-----------|---------|-----------|
| `org.jetbrains.compose` | Shared Compose UI | `commonMain` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` | Coroutines | `commonMain` |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | JSON parsing | `commonMain` |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | ViewModel | `commonMain` / `androidMain` |
| `androidx.glance:glance-appwidget` | Compose-based widgets | `androidMain` |
| Ktor Client (optional) | HTTP if needed | `commonMain` |

### 2.3 expect/actual Pattern

Use `expect`/`actual` for platform-specific UDP socket access:

```kotlin
// commonMain
expect class UdpSocket() {
    suspend fun send(address: String, port: Int, data: ByteArray)
    suspend fun receive(timeoutMs: Long): UdpPacket?
    fun close()
}

// androidMain — java.net.DatagramSocket
// desktopMain — java.net.DatagramSocket (same JVM API, but broadcast on all NICs)
```

---

## 3. WiZ Local UDP Protocol — Complete Reference

### 3.1 Transport

| Property | Value |
|----------|-------|
| Transport | UDP (connectionless datagrams) |
| Command Port | **38899** (send commands TO bulbs) |
| Heartbeat/Listen Port | **38900** (bulbs broadcast status FROM here) |
| Payload | UTF-8 JSON, one object per datagram |
| Authentication | **None** — any device on the LAN can control bulbs |
| Prerequisite | "Allow local communication" must be enabled in the official WiZ app (Settings → Security) |

### 3.2 Message Format

Every message is a JSON object with a `"method"` field and optional `"params"`:

```json
{
  "method": "<methodName>",
  "id": <optional_int>,
  "params": { ... }
}
```

Responses include `"result"` or `"error"`:

```json
{ "method": "setPilot", "env": "pro", "result": { "success": true } }
```

### 3.3 Methods Reference

#### 3.3.1 Get Methods (query state)

| Method | Description | Example Request |
|--------|------------|-----------------|
| `getPilot` | Get current bulb state | `{"method":"getPilot","params":{}}` |
| `getSystemConfig` | Get hardware config | `{"method":"getSystemConfig","params":{}}` |
| `getDevInfo` | Get device info (MAC, firmware) | `{"method":"getDevInfo","params":{}}` |
| `getUserConfig` | Get user configuration | `{"method":"getUserConfig","params":{}}` |
| `getWifiConfig` | Get WiFi configuration | `{"method":"getWifiConfig","params":{}}` |

**`getPilot` response examples:**

```json
// Color temperature mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-60,"src":"","state":true,"sceneId":0,"temp":5075,"dimming":47}}

// Scene mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-65,"src":"","state":true,"sceneId":12,"speed":100,"temp":4200,"dimming":47}}

// Rhythm mode
{"method":"getPilot","env":"pro","result":{"mac":"a8bb50a4f94d","rssi":-63,"src":"","state":true,"sceneId":14,"speed":100,"dimming":100,"schdPsetId":9}}
```

#### 3.3.2 Set Methods (control)

| Method | Description | Example Request |
|--------|------------|-----------------|
| `setPilot` | Set light state (color, temp, scene, on/off) | See below |
| `registration` | Register for heartbeat packets | `{"method":"registration","id":105,"params":{"phoneIp":"10.0.0.1","phoneMac":"aaaaaaaaaaaa","register":true}}` |
| `pulse` | Pulse effect | `{"method":"pulse","params":{"delta":-15,"duration":300}}` |
| `reboot` | Reboot bulb | `{"method":"reboot","params":{}}` |
| `reset` | Factory reset | `{"method":"reset","params":{}}` |

#### 3.3.3 Sync Methods (heartbeats — sent BY the bulb)

| Method | Description |
|--------|------------|
| `syncPilot` | Periodic state broadcast |
| `syncUserConfig` | User config sync |
| `syncSystemConfig` | System config sync |
| `syncSchdPset` | Schedule preset sync |

### 3.4 `setPilot` Parameters

This is the primary control method. Params:

| Parameter | Type | Range | Description |
|-----------|------|-------|-------------|
| `state` | `Boolean` | `true`/`false` | On/off |
| `r` | `Int` | 0–255 | Red channel |
| `g` | `Int` | 0–255 | Green channel |
| `b` | `Int` | 0–255 | Blue channel |
| `c` | `Int` | 0–255 | Cool white LED |
| `w` | `Int` | 0–255 | Warm white LED |
| `dimming` | `Int` | 10–100 | Brightness percentage |
| `temp` | `Int` | 2200–6500 | Color temperature (Kelvin) |
| `sceneId` | `Int` | 1–35 | Predefined scene ID |
| `speed` | `Int` | 20–200 | Dynamic scene speed (%) |
| `schdPsetId` | `Int` | — | Rhythm/schedule preset ID |

**Usage examples:**

```json
// Turn on with white at 50% brightness
{"method":"setPilot","params":{"state":true,"dimming":50,"temp":4000}}

// Set RGB color
{"method":"setPilot","params":{"r":255,"g":128,"b":0,"dimming":80}}

// Activate scene (e.g., Ocean = 1)
{"method":"setPilot","params":{"sceneId":1}}

// Turn off
{"method":"setPilot","params":{"state":false}}
```

### 3.5 Scene ID Table

| ID | Scene | ID | Scene | ID | Scene |
|----|-------|----|-------|----|-------|
| 1 | Ocean | 13 | True Colors | 25 | Forest |
| 2 | Romance | 14 | TV Time | 26 | Deep Dive |
| 3 | Sunset | 15 | Plant Growth | 27 | Spring |
| 4 | Party | 16 | Spring | 28 | Summer |
| 5 | Fireplace | 17 | Summer | 29 | Fall |
| 6 | Cozy | 18 | Fall | 30 | Deepdive |
| 7 | Forest | 19 | Deepdive | 31 | Jungle |
| 8 | Pastel Colors | 20 | Jungle | 32 | Mojito |
| 9 | Wake Up | 21 | Mojito | 33 | Club |
| 10 | Bedtime | 22 | Club | 34 | Christmas |
| 11 | Warm White | 23 | Christmas | 35 | Halloween |
| 12 | Daylight | 24 | Halloween | | |

> **Note**: Scene IDs vary across bulb firmware versions. Query `getDevInfo` and cross-reference with the [pywizlight scenes.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py) for the canonical mapping.

### 3.6 Discovery

Broadcast a `getPilot` or `registration` message to `255.255.255.255:38899` (or the subnet broadcast address). All WiZ bulbs on the LAN will respond with their state, including their MAC address.

```json
// Discovery broadcast
{"method":"registration","params":{"phoneIp":"<YOUR_IP>","phoneMac":"AAAAAAAAAAAA","register":false}}
```

**Critical: Multi-NIC broadcast (Windows)**
On Windows with multiple network adapters, `255.255.255.255` only goes out on the default route. You MUST enumerate all `NetworkInterface` instances and broadcast on each subnet's broadcast address. Use `java.net.NetworkInterface.getNetworkInterfaces()`.

### 3.7 Error Codes

| Code | Meaning |
|------|---------|
| -32700 | Parse error |
| -32600 | Invalid request |
| -32601 | Method not found |
| -32602 | Invalid params |
| -32603 | Internal error |

### 3.8 Networking Best Practices

- **Retries**: UDP is lossy. Send each command up to 3–5 times with 200–500ms intervals until a response is received.
- **Throttling**: On Android, slider changes (brightness, color) must be throttled (~100ms debounce) to avoid flooding the bulb.
- **Threading**: ALL network I/O must run on `Dispatchers.IO`, never on the main thread. Android will throw `NetworkOnMainThreadException`.
- **Timeout**: Wait max 2–5 seconds for a response before declaring the bulb unreachable.
- **Heartbeat listener**: Bind a UDP socket to port 38900 to receive `syncPilot` broadcasts and keep state up-to-date passively.

---

## 4. Shared Architecture (commonMain)

### 4.1 Data Models

```kotlin
// commonMain/model/WizBulb.kt
@Serializable
data class WizBulb(
    val ip: String,
    val mac: String,
    var state: Boolean = false,
    var dimming: Int = 100,
    var sceneId: Int = 0,
    var temp: Int? = null,
    var r: Int? = null, var g: Int? = null, var b: Int? = null,
    var rssi: Int = 0,
    var speed: Int? = null,
    var alias: String = ""      // user-assigned name
)

@Serializable
data class WizRequest(val method: String, val params: JsonObject = buildJsonObject {})

@Serializable
data class WizResponse(
    val method: String,
    val env: String? = null,
    val result: JsonObject? = null,
    val error: JsonObject? = null
)
```

### 4.2 Protocol Layer

```kotlin
// commonMain/protocol/WizProtocol.kt
class WizProtocol(private val socket: UdpSocket) {

    suspend fun getPilot(ip: String): WizResponse { ... }
    suspend fun setPilot(ip: String, params: Map<String, Any>): Boolean { ... }
    suspend fun turnOn(ip: String, dimming: Int = 100) { ... }
    suspend fun turnOff(ip: String) { ... }
    suspend fun setColor(ip: String, r: Int, g: Int, b: Int, dimming: Int = 100) { ... }
    suspend fun setTemperature(ip: String, temp: Int, dimming: Int = 100) { ... }
    suspend fun setScene(ip: String, sceneId: Int) { ... }
    suspend fun discover(broadcastAddress: String): List<WizBulb> { ... }
}
```

### 4.3 State Management

Use a `StateFlow`-based repository:

```kotlin
// commonMain/repository/BulbRepository.kt
class BulbRepository(private val protocol: WizProtocol) {
    private val _bulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    val bulbs: StateFlow<List<WizBulb>> = _bulbs.asStateFlow()

    suspend fun discoverBulbs() { ... }
    suspend fun refreshBulb(mac: String) { ... }
    suspend fun toggleBulb(mac: String) { ... }
    suspend fun setBrightness(mac: String, dimming: Int) { ... }
    suspend fun setColor(mac: String, r: Int, g: Int, b: Int) { ... }
}
```

### 4.4 Persistence

Store bulb configurations (IP, alias, last-known state) with:
- **Android**: `SharedPreferences` or DataStore
- **Desktop**: `java.util.prefs.Preferences` or a JSON file in the user's app data directory

Use `expect`/`actual` for `BulbStorage` interface.

---

## 5. Android Platform Integration

### 5.1 Quick Settings Tile (`TileService`)

**Purpose**: Toggle a bulb on/off directly from the notification shade.

**API**: `android.service.quicksettings.TileService` (API 24+)

**Implementation**:

```kotlin
// androidMain
class WizTileService : TileService() {
    override fun onStartListening() {
        // Update tile state from BulbRepository
        qsTile.state = if (bulbIsOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        qsTile.label = "WiZ: ${bulb.alias}"
        qsTile.updateTile()
    }

    override fun onClick() {
        // Toggle the bulb — MUST run network on background thread
        serviceScope.launch(Dispatchers.IO) {
            repository.toggleBulb(targetMac)
        }
    }
}
```

**Manifest registration**:
```xml
<service
    android:name=".WizTileService"
    android:label="WiZ Light"
    android:icon="@drawable/ic_bulb"
    android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"
    android:exported="true">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>
```

**Tile states**: `Tile.STATE_ACTIVE`, `Tile.STATE_INACTIVE`, `Tile.STATE_UNAVAILABLE`.

**Prompting user to add tile** (API 33+):
```kotlin
StatusBarManager.requestAddTileService(
    ComponentName(context, WizTileService::class.java),
    "WiZ Light",
    Icon.createWithResource(context, R.drawable.ic_bulb),
    executor,
    resultCallback
)
```

### 5.2 Device Controls (`ControlsProviderService`)

**Purpose**: Expose bulbs in the Android 11+ power-menu device controls panel.

**API**: `android.service.controls.ControlsProviderService` (API 30+)

**Key methods to implement**:

```kotlin
class WizControlsService : ControlsProviderService() {

    // Called when system wants to enumerate available controls
    override fun createPublisherForAllAvailable(): Flow.Publisher<Control> {
        // Return stateless Control objects for each discovered bulb
        return FlowAdapters.toFlowPublisher(flow {
            repository.bulbs.value.forEach { bulb ->
                emit(Control.StatelessBuilder(bulb.mac, pendingIntent)
                    .setTitle(bulb.alias)
                    .setSubtitle(bulb.ip)
                    .setDeviceType(DeviceTypes.TYPE_LIGHT)
                    .build())
            }
        }.asPublisher())
    }

    // Called for subscribed controls — return stateful controls with current state
    override fun createPublisherFor(controlIds: List<String>): Flow.Publisher<Control> {
        // Return Control.StatefulBuilder with ToggleTemplate or RangeTemplate
    }

    // Called when user interacts with a control
    override fun performControlAction(controlId: String, action: ControlAction, consumer: Consumer<Int>) {
        when (action) {
            is BooleanAction -> { /* toggle on/off */ }
            is FloatAction -> { /* set brightness */ }
        }
        consumer.accept(ControlAction.RESPONSE_OK)
    }
}
```

**Manifest**:
```xml
<service
    android:name=".WizControlsService"
    android:label="WiZ Lights"
    android:permission="android.permission.BIND_CONTROLS"
    android:exported="true">
    <intent-filter>
        <action android:name="android.service.controls.ControlsProviderService" />
    </intent-filter>
</service>
```

**Control templates**:
- `ToggleTemplate` — on/off switch
- `RangeTemplate` — brightness slider (min=10, max=100, step=1)
- `ToggleRangeTemplate` — combined toggle + slider

### 5.3 Home Screen Widgets (`AppWidgetProvider`)

**Purpose**: Persistent home-screen widget with per-bulb toggle buttons.

**Two approaches**:

1. **Traditional**: `AppWidgetProvider` + `RemoteViews` XML layouts
2. **Modern (recommended)**: Jetpack Glance (`androidx.glance:glance-appwidget`) — write widget UI in Compose

**Glance approach**:

```kotlin
class WizWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val bulbs = // load from storage
            Column {
                bulbs.forEach { bulb ->
                    Row {
                        Text(bulb.alias)
                        Switch(
                            checked = bulb.state,
                            onCheckedChange = actionRunCallback<ToggleBulbAction>(
                                actionParametersOf(macKey to bulb.mac)
                            )
                        )
                    }
                }
            }
        }
    }
}

class ToggleBulbAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val mac = parameters[macKey]
        // Toggle via BulbRepository on Dispatchers.IO
    }
}
```

**Manifest** (for both approaches):
```xml
<receiver android:name=".WizWidgetReceiver" android:exported="true">
    <intent-filter>
        <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
    </intent-filter>
    <meta-data
        android:name="android.appwidget.provider"
        android:resource="@xml/wiz_widget_info" />
</receiver>
```

**`res/xml/wiz_widget_info.xml`**:
```xml
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="180dp"
    android:minHeight="40dp"
    android:updatePeriodMillis="1800000"
    android:initialLayout="@layout/wiz_widget_initial" />
```

### 5.4 Android Permissions

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE" />
```

---

## 6. Windows/Desktop Platform Integration

### 6.1 Compose Desktop Entry Point

```kotlin
// desktopMain/Main.kt
fun main() = application {
    val repository = remember { BulbRepository(WizProtocol(UdpSocketDesktop())) }

    // System Tray (runs even when window is hidden)
    val trayState = rememberTrayState()
    Tray(
        state = trayState,
        icon = painterResource("icon.png"),
        tooltip = "WiZ Controller",
        menu = {
            repository.bulbs.collectAsState().value.forEach { bulb ->
                CheckboxItem(
                    text = "${bulb.alias} (${if (bulb.state) "ON" else "OFF"})",
                    checked = bulb.state,
                    onCheckedChange = { scope.launch { repository.toggleBulb(bulb.mac) } }
                )
            }
            Separator()
            Item("Refresh", onClick = { scope.launch { repository.discoverBulbs() } })
            Item("Exit", onClick = ::exitApplication)
        }
    )

    // Optional main window
    var showWindow by remember { mutableStateOf(true) }
    if (showWindow) {
        Window(
            onCloseRequest = { showWindow = false }, // hide, don't exit
            title = "WiZ Controller",
            icon = painterResource("icon.png")
        ) {
            App(repository) // shared Compose UI from commonMain
        }
    }
}
```

### 6.2 System Tray Features

The Compose Desktop `Tray` composable provides:
- Tray icon (custom `Painter` or resource image)
- Right-click context menu with `Item`, `CheckboxItem`, `Separator`, `Menu` (sub-menus)
- `TrayState.sendNotification(Notification)` — native OS toast notifications (3 types: `notify`, `warn`, `error`)
- Tray-only mode (no window) is supported

### 6.3 Desktop-Specific Considerations

- **Multi-NIC broadcast**: Enumerate all `NetworkInterface` instances and send discovery broadcast on each subnet.
- **Window minimize-to-tray**: On close request, hide the window instead of exiting. The app continues running in the tray.
- **Packaging**: Use `jpackage` Gradle task for `.msi`/`.exe` distribution.

---

## 7. Lessons from Previous Implementation

Based on the previous Flutter-based WiZ app (conversation `5bbfea3e`), these issues were encountered and must be avoided:

| Issue | Root Cause | Fix in KMP |
|-------|-----------|------------|
| Windows discovery failure | Broadcasting only on default NIC | Broadcast on ALL `NetworkInterface` addresses |
| Android slider crashes | Network calls on main thread | Enforce `Dispatchers.IO` + 100ms debounce |
| Single-bulb limitation | Hardcoded single-bulb state | Use `List<WizBulb>` from the start, keyed by MAC |
| Flutter native interop bugs | Platform channel instability | Pure Kotlin — no interop layer needed |

---

## 8. Project Initialization

### 8.1 Creating the Project

Use the **Kotlin Multiplatform Wizard**: https://kmp.jetbrains.com/

Select targets:
- ✅ Android
- ✅ Desktop (JVM)
- ❌ iOS (not needed)
- ❌ Web (not needed)

This generates the scaffold with `composeApp/src/{commonMain,androidMain,desktopMain}`.

### 8.2 Build & Run

```bash
# Android
./gradlew :composeApp:installDebug

# Desktop
./gradlew :composeApp:run

# Package desktop for distribution
./gradlew :composeApp:packageMsi   # Windows
```

### 8.3 Minimum Android SDK

- `minSdk = 26` (API 26 for basic features)
- Quick Settings tiles: API 24+ (`TileService`)
- Device Controls: API 30+ (`ControlsProviderService`)
- Widget prompt: API 33+ (`requestAddTileService`)
- Glance widgets: Works on API 26+

---

## 9. File & Module Layout (Recommended)

```
composeApp/src/
├── commonMain/kotlin/com/wiz/controller/
│   ├── model/
│   │   ├── WizBulb.kt
│   │   ├── WizRequest.kt
│   │   └── WizResponse.kt
│   ├── protocol/
│   │   ├── WizProtocol.kt          # All setPilot/getPilot/discovery logic
│   │   └── UdpSocket.kt            # expect declaration
│   ├── repository/
│   │   ├── BulbRepository.kt       # StateFlow-based state management
│   │   └── BulbStorage.kt          # expect declaration for persistence
│   ├── viewmodel/
│   │   └── BulbViewModel.kt        # Shared ViewModel
│   └── ui/
│       ├── App.kt                   # Root composable
│       ├── BulbListScreen.kt
│       ├── BulbControlScreen.kt
│       └── theme/
│           └── Theme.kt
├── androidMain/kotlin/com/wiz/controller/
│   ├── MainActivity.kt
│   ├── platform/
│   │   ├── UdpSocketAndroid.kt      # actual implementation
│   │   └── BulbStorageAndroid.kt    # actual implementation
│   ├── tile/
│   │   └── WizTileService.kt
│   ├── controls/
│   │   └── WizControlsService.kt
│   └── widget/
│       ├── WizWidget.kt
│       └── WizWidgetReceiver.kt
├── desktopMain/kotlin/com/wiz/controller/
│   ├── Main.kt                      # fun main(), Tray setup
│   └── platform/
│       ├── UdpSocketDesktop.kt      # actual implementation
│       └── BulbStorageDesktop.kt    # actual implementation
└── commonMain/composeResources/     # Shared icons, strings
```

---

## 10. Reference Links

### WiZ Protocol
- [pywizlight](https://github.com/sbidy/pywizlight) — Most complete Python reference (527 ★)
- [wiz-local-control](https://github.com/Suisse00/wiz-local-control) — NodeJS/TypeScript reference
- [wizsla](https://github.com/airtaki/wizsla) — REST API wrapper for WiZ
- [local-smart-home-control](https://github.com/ankurkakroo2/local-smart-home-control) — Python toolkit with WiZ protocol analysis
- [Cycling74 Forum](https://cycling74.com/forums/controlling-wiz-wifi-led-rgb-lightbulbs) — Port numbers and parameter documentation
- [Home Assistant WiZ](https://www.home-assistant.io/integrations/wiz/) — Official HA integration (local push)
- [HA Community Thread](https://community.home-assistant.io/t/ability-to-control-philips-wiz-connected-wifi-smart-led-lights/145953) — Reverse-engineering discussion
- [WiZ Pro API Docs](https://docs.pro.wizconnected.com/#introduction) — Official (limited) API documentation

### Android APIs
- [Quick Settings Tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles) — `TileService` guide
- [Device Controls](https://developer.android.com/reference/kotlin/android/service/controls/ControlsProviderService) — `ControlsProviderService` API
- [AppWidgetProvider](https://developer.android.com/reference/android/appwidget/AppWidgetProvider) — Widget API
- [Jetpack Glance](https://developer.android.com/jetpack/androidx/releases/glance) — Compose-based widgets

### Compose Multiplatform
- [KMP Getting Started](https://kotlinlang.org/docs/multiplatform/get-started.html)
- [Compose Desktop Tray/Notifications](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Tray_Notifications_MenuBar_new/README.md)
- [ComposeNativeTray](https://github.com/kdroidFilter/ComposeNativeTray) — Advanced tray library
- [Desktop Components](https://kotlinlang.org/docs/multiplatform/compose-desktop-components.html)
