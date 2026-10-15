# AGENTS.md — Bulbous: WiZ Bulb Controller (Kotlin/Compose Multiplatform)

> **REQUIREMENT**: Before reading this document, YOU MUST read and use [TODO.md](./TODO.md). This file tracks active tasks and MUST be updated for EVERY prompt/run.

> **Purpose**: This document is the single source of truth for any LLM or developer working on this project: protocol reference, architecture, and platform integration details. Build-environment specifics (WSL/Gradle/JDK quirks) live in [CLAUDE.md](./CLAUDE.md); repo-wide policies live in `.specs-fire/standards/constitution.md`.

> **IMPORTANT — Git**: Commit directly to `main` with imperative subject lines (e.g. "Fix background service startup"). No dev/master split, no PR gate. Validate locally (`:composeApp:compileDebugKotlin :composeApp:jvmTest`) before committing. Do not push unless asked.

> **IMPORTANT — Environment**: Development happens from **WSL against the Windows toolchain**. Run Gradle via `cmd.exe /c "set JAVA_HOME=<path>&& gradlew.bat <tasks> --console=plain"` (WSL's JDK 25 is newer than this Gradle line supports). `gradlew` is pinned LF + executable via `.gitattributes` for Linux/CI. See CLAUDE.md for JDK paths and the desktop-packaging jpackage gotcha.

> **IMPORTANT — No emojis**: NEVER use emojis anywhere in the codebase. This includes UI text, comments, documentation, commit messages, or any other files.

---

## 1. Project Overview

**Bulbous** (package `com.rtapps.bulbous`) is a **multi-bulb WiZ smart-light controller** targeting **Android** and **Windows (Desktop/JVM)** via **Kotlin Compose Multiplatform (CMP)**. The app controls WiZ bulbs over the **local LAN** using a reverse-engineered **UDP + JSON** protocol — no cloud dependency.

### 1.1 Target Platforms

| Platform | UI Framework | Platform-Specific Features |
|----------|-------------|---------------------------|
| Android  | Compose (Jetpack) | Quick Settings tile, Device Controls, Glance home-screen widget |
| Windows  | Compose Desktop (JVM) | System tray icon with per-bulb context menu, notifications |

### 1.2 Core Features

- **Multi-bulb support** — discover and control N bulbs simultaneously, keyed by MAC.
- **Homes and Rooms** — bulbs belong to homes (auto-switched by Wi-Fi network via `HomeAutoSwitcher`); Rooms are virtual bulbs that fan commands out to members in parallel.
- **Shared logic** — WiZ protocol, discovery, state management, and all screens live in `commonMain`.
- **Android integrations** — Quick Settings `TileService`, `ControlsProviderService`, Glance `AppWidget`.
- **Windows integration** — Compose Desktop `Tray` with per-bulb toggle menu items; window hides to tray on close.
- **Resilient networking** — UDP retries, rate limiting, broadcast on all NICs (Windows multi-adapter fix), `Dispatchers.IO` enforcement, optimistic updates with rollback.

---

## 2. Technology Stack

Two Gradle modules: `:composeApp` (the KMP app) and `:baselineprofile` (androidx.baselineprofile test module for startup-profile generation; needs a device/emulator).

### 2.1 Versions (see `gradle/libs.versions.toml` for the authoritative list)

| Component | Version |
|-----------|---------|
| Kotlin | 2.4.21 |
| AGP | 8.13.2 |
| Gradle (wrapper) | 9.5.1 |
| Compose Multiplatform | 1.11.1 |
| material3 (M3 Expressive) | 1.11.0-alpha07 |
| AndroidX lifecycle (JetBrains) | 2.10.0 |
| kotlinx-coroutines | 1.11.0 (+ `-jdk9` for Controls `Flow.asPublisher`) |
| kotlinx-serialization-json | 1.11.0 |
| Koin (DI) | 4.2.2 |
| Glance (widgets) | 1.2.0 |
| haze (backdrop blur) | 1.7.2 |
| Android SDK | min 26 / target 36 / compile 36 |

Ceilings (upgraded 2026-10-14, ticket #3): the 2026 Compose family (CMP 1.12+/material3 1.5+/lifecycle 2.11/haze 2) declares `minAndroidGradlePluginVersion=9.1` and `minCompileSdk=37` in its AAR metadata; AGP 9 in turn drops KMP compatibility with `com.android.application` in a single module (the Android entry point must move to its own module). AGP 8.13.2 + Gradle 9.5.1 is therefore the newest toolchain this module layout supports. Gradle 9.6+ is blocked too: it removed the `InternalProblems` API AGP 8.x still uses.

Known trap, re-tested on material3 1.11.0-alpha07 (and 1.12.0-alpha03): an overflowing `ButtonGroup` whose measure receives an exact-width constraint (`Modifier.fillMaxWidth()`) still throws `IllegalArgumentException: maxWidth must be >= than minWidth` inside `ModalBottomSheet` (`ButtonGroupMeasurePolicy.measure`: it copies a narrower `maxWidth` onto constraints whose `minWidth` equals the sheet width). Keep the group wrap-content (no `fillMaxWidth`) — a `fillMaxWidth` parent Box is fine, the group itself must not be exact-width. Guard (ticket #15): bottom sheets ship without `ButtonGroup` at all — the center quick-actions sheet (`ui/shell/QuickActionsSheet.kt`) uses plain buttons and rows, so no sheet path reaches the crash; revisit only once an upgraded library line is re-tested against it.

Release builds: R8 minification + resource shrinking on Android (`composeApp/proguard-rules.pro` — kotlinx.serialization and Glance keep rules, Log.v/d stripping); ProGuard-optimized (unobfuscated) desktop release with a jlink-trimmed JRE (`desktop-proguard-rules.pro`).

### 2.2 expect/actual Pattern

Platform splits use `expect`/`actual` with suffixed files (`Foo.kt` in `commonMain`, `Foo.android.kt` / `Foo.jvm.kt` in the platform source sets). Current expect/actual boundaries:

- `network/UdpSocket`, `network/UdpSocketPool` — `java.net.DatagramSocket` on both platforms; JVM adds all-NIC broadcast with a 60s-cached NIC enumeration.
- `network/WifiManager` — SSID/BSSID access for home auto-switching.
- `repository/core/BulbStorage` — SharedPreferences on Android; `FileBulbStorage` (JSON file, JVM-only by location, not an `actual`) on desktop.
- `util/`: `AppLogger`, `HapticFeedback`, `Platform`, `TimeUtils`, `HttpLogServer`, `AppBackHandler`.

`-Xexpect-actual-classes` is enabled on both targets.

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

The app validates the response `id` against the request to prevent UDP cross-talk between concurrent commands.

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
| `sceneId` | `Int` | 1–35, 40 | Predefined scene ID |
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
| 1 | Ocean | 13 | Cool White | 25 | Forest |
| 2 | Romance | 14 | Night Light | 26 | Deep Dive |
| 3 | Sunset | 15 | Plant Growth | 27 | Spring |
| 4 | Party | 16 | Spring | 28 | Summer |
| 5 | Fireplace | 17 | Summer | 29 | Fall |
| 6 | Cozy | 18 | Fall | 30 | Deepdive |
| 7 | Forest | 19 | Deepdive | 31 | Jungle |
| 8 | Pastel Colors | 20 | Jungle | 32 | Mojito |
| 9 | Wake Up | 21 | Mojito | 33 | Club |
| 10 | Bedtime | 22 | Club | 34 | Christmas |
| 11 | Warm White | 23 | Christmas | 35 | Halloween |
| 12 | Daylight | 24 | Halloween | 40 | Dim to Warm |

> **Note**: Scene IDs vary across bulb firmware versions. Query `getDevInfo` and cross-reference with the [pywizlight scenes.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py) for the canonical mapping. The app implements scenes 1–35 plus 40 (Dim to Warm).

### 3.6 Discovery

Broadcast a `getPilot` or `registration` message to `255.255.255.255:38899` (or the subnet broadcast address). All WiZ bulbs on the LAN will respond with their state, including their MAC address.

```json
// Discovery broadcast
{"method":"registration","params":{"phoneIp":"<YOUR_IP>","phoneMac":"AAAAAAAAAAAA","register":false}}
```

**Critical: Multi-NIC broadcast (Windows)**
On Windows with multiple network adapters, `255.255.255.255` only goes out on the default route. You MUST enumerate all `NetworkInterface` instances and broadcast on each subnet's broadcast address. Implemented in `UdpSocketPool.jvm.kt` with the NIC enumeration cached for 60s.

Discovery runs a 10s time-based loop (not a fixed iteration count). A per-IP subnet deep-scan fallback exists for bulbs that don't answer broadcasts, capped by `WizConstants.SUBNET_SCAN_CONCURRENCY`.

### 3.7 Error Codes

| Code | Meaning |
|------|---------|
| -32700 | Parse error |
| -32600 | Invalid request |
| -32601 | Method not found |
| -32602 | Invalid params |
| -32603 | Internal error |

### 3.8 Networking Rules (enforced in code — keep them intact)

- **Retries**: UDP is lossy. Commands retry with intervals until a response is received.
- **Rate limiting**: `network/RateLimiter` guards command floods; the rate-limit check runs BEFORE encode/socket work in `sendCommand`.
- **Throttling**: Slider changes (brightness, color) are debounced (~100ms); responsive post-control polls are debounced per-MAC.
- **Threading**: ALL network I/O runs on `Dispatchers.IO`, never the main thread. Android throws `NetworkOnMainThreadException` otherwise.
- **Timeout**: Wait max 2–5 seconds for a response before declaring the bulb unreachable.
- **Refresh economics**: periodic refresh polls only physical, non-hidden bulbs (1 `getPilot` per bulb steady-state; `getSystemConfig` only when capabilities are missing). No-op refreshes skip emission and persistence.

---

## 4. Shared Architecture (commonMain)

All paths below are relative to `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/`.

### 4.1 Data Models (`model/`)

- `WizBulb.kt` — the central entity, `@Immutable` with all-`val` fields (the repository is fully copy-on-write). Key fields beyond bulb state: `alias`, `homeId`, `isHidden`, `isRoom`. Rooms are virtual bulbs whose MAC starts with `WizBulb.ROOM_MAC_PREFIX` (`"room_"`); use the `List<WizBulb>.physical()` / `.rooms()` extensions instead of string checks.
- `WizMessages.kt` — request/response DTOs (kotlinx.serialization).
- `WizHome.kt`, `Room.kt`, `AppSettings.kt`, `WizError.kt`, `BulbousConstants.kt` (named constants — no magic numbers).

### 4.2 Protocol Layer (`protocol/`)

- `WizMessageCodec.kt` — pure JSON encode/decode, the most heavily unit-tested unit.
- `BulbousProtocol.kt` — public protocol facade.
- `protocol/core/` — `BulbousDiscovery` (broadcast + subnet scan), `BulbousBulbControl` (setPilot/getPilot per bulb), `BulbousProtocolCore` (send/receive with id validation).

### 4.3 State Management (`repository/`)

`BulbRepository` owns `StateFlow<List<WizBulb>>` but is deliberately decomposed; do not grow it back into a god class. Collaborators:

| Class | Responsibility |
|-------|---------------|
| `DiscoveryCoordinator` | discover + refresh-by-IP |
| `BulbRefresher` | single-bulb refresh with discovery fallback |
| `BulbCrudOperations` | add/update/remove/clear |
| `GlobalActionExecutor` | toggleAll / setGlobal* fanout |
| `HomeRoomManager` | home/Room CRUD |
| `HomeAutoSwitcher` | Wi-Fi (BSSID/SSID) home switching loop with backoff |
| `RoomVirtualBulb` | pure Room-state aggregation |
| `BulbActionsFacade` | THE single place for active-home + `!isHidden` visibility filtering; all Android platform surfaces consume it (`awaitReady`, `visibleEntities`, `toggleEntity`, `toggleAllVisible`) |

Patterns to preserve: optimistic updates with exact-snapshot rollback (`withOptimisticUpdate`), single-lock state mutation (`BulbStateManager`), `applyToRoomOrBulb` fanout helper, repository-owned 300ms responsive poll after control actions (ViewModel must NOT schedule its own refreshes).

`repository/core/` — `BulbPersistence`, `BulbStateManager`, `BulbStorage` (expect), `BulbStoragePersistenceAdapter`, `RoomsMigration` (the settings read path: accepts the groups-era `"groups"` key and `group_`-prefixed Room ids, upgrades them on load — the only place legacy vocabulary may appear). **Never silently rename persisted keys** (SharedPreferences keys, JSON schema) — breaking storage changes need an explicit migration note.

### 4.4 ViewModel (`viewmodel/`)

`BulbViewModel` is a thin delegation layer over `DiscoveryController` and `HomeRoomController` (plain classes constructed inline — not Koin-managed, since they close over `viewModelScope`). `ThemeViewModel` handles theme state.

### 4.5 DI (`di/`)

Koin. `AppModule.kt` in common, `PlatformModule.android.kt` / `PlatformModule.jvm.kt` per platform. There is ONE `BulbRepository` singleton; never construct repositories ad hoc.

### 4.6 UI (`ui/`)

Design system v2 — Material 3 Expressive (canonical decision in `docs/adr/0001-m3-expressive-design-system.md`; the One UI 8.5 / "Calm+Glow" spec in `docs/design/` is historical):

- `ui/theme/` — `Theme.kt` (`MaterialExpressiveTheme` with the expressive `MotionScheme`, M3 baseline color scheme, app typeface on the M3E type scale, `LocalReduceMotion`), `ExtendedColors.kt` (`BulbousTheme.colors`: ink2/ink3/chip/glow/statusOnline/..., derived from the active `ColorScheme`), `Shapes.kt` (`BulbousShapes.card/dialog/pill/compact` + squircle), `Spacing.kt`. Use tokens, never literal colors/radii/spacing.
- `ui/shell/` — the app shell: `AppShell.kt` (2 tabs Luces | Ajustes + center quick-actions button, Control/Manage as pushed routes, bottom bar leaves the screen while a pushed route shows), `QuickActionsSheet.kt` (the center sheet: whole-home on/off + saved Scenes), `ShellNav.kt` (route/tab state), `ErrorSurface.kt` (the one root-level error banner, in the layout flow so it never covers actions).
- `ui/components/` — shared controls replace raw Material equivalents: `BulbousSwitch`, `BulbousSlider`/`BulbousGradientSlider`/`BrightnessSliderControl`, `SquircleIconBox`, `SceneTileGrid`, `ColorWheel` (rasterized once per size via `drawWithCache` — keep it that way, it was the worst UI hotspot).
- **Dialogs**: everything goes through `OneUiDialog` (real backdrop blur via haze; `App.kt` root is the `hazeSource` and the only `hazeEffect` consumer), which submits itself to the app's single `DialogHost` (`ui/components/DialogHost.kt`, rendered once from `App.kt`) — one dialog at a time, a second request replaces the first. Never add a raw `AlertDialog`/`Dialog`.
- `ui/screens/` — `LucesScreen`, `BulbControlScreen` (+ `control/` sections), `ManageScreen` (+ `manage/` sections, sections keyed on the route's `ManageSection`), `SettingsScreen`, `OnboardingScreen`, `ScanningScreen`.
- Strings are localized (EN + ES) in `composeResources/values(-es)/strings.xml`; keep both in sync.

---

## 5. Android Platform Integration (androidMain)

Package `com.rtapps.bulbous`; all surfaces resolve dependencies via Koin and await repository readiness (`BulbActionsFacade.awaitReady()`) before acting — never read `bulbs.value` before initialization completes.

| Surface | Class | Notes |
|---------|-------|-------|
| Quick Settings tile | `tile/BulbousTileService` | Multi-bulb dialog (localized strings), toggle-all support |
| Device Controls (API 30+) | `controls/BulbousControlsService` | `ToggleTemplate`/`RangeTemplate`; uses kotlinx-coroutines-jdk9 `Flow.asPublisher()` collected on the service scope (do NOT hand-roll Flow→Publisher adapters — the old one leaked scopes) |
| Home-screen widget | `widget/BulbousWidget` (Glance) + `BulbousWidgetReceiver`, `ToggleBulbAction`, `RefreshAction`, `WidgetUpdater` | Repository subscription is gated on `hasWidgets()` with `onEnabled`/`onDisabled` lifecycle |
| App entry | `BulbousApplication` (Koin init, logger `appContext`), `MainActivity` (held via `WeakReference`, never a static strong ref) |

**Permissions** (manifest — keep minimal):

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.VIBRATE" />
```

`CHANGE_WIFI_MULTICAST_STATE` was deliberately removed (no MulticastLock exists) — do not re-add without one.

Visibility rule: platform surfaces must NOT re-derive `bulbs.filter { it.homeId == activeHomeId && !it.isHidden }` locally — that filter lives only in `BulbActionsFacade`.

---

## 6. Windows/Desktop Platform Integration (jvmMain)

- `main.kt` — entry point (`com.rtapps.bulbous.MainKt`), Koin init, HiDPI setup (`sun.java2d.dpiaware=true` for Windows multi-monitor scaling), loads persisted bulbs on launch.
- `BulbousTray.kt` — system tray with per-bulb toggle menu (`TrayBulbEntry` projection + `distinctUntilChanged` so the menu only rebuilds on real changes). Window close hides to tray; Exit quits.
- `FileBulbStorage.kt` — JSON persistence in the user's app-data directory; all I/O on `Dispatchers.IO` (first-frame jank fix — keep it off the main thread).
- **Packaging**: `packagePortableRelease` (portable ZIP), `packageMsi`. Needs a full JDK with jpackage — Android Studio JBR lacks it; see CLAUDE.md. The trimmed JRE modules (`java.instrument`, `jdk.unsupported`) come from `:composeApp:suggestRuntimeModules` — re-run it after adding dependencies that touch new JDK modules.

---

## 7. Lessons from Previous Implementations

From the earlier Flutter-based WiZ app and later audits — these regressions must not come back:

| Issue | Root Cause | Fix in place |
|-------|-----------|--------------|
| Windows discovery failure | Broadcasting only on default NIC | Broadcast on ALL `NetworkInterface` addresses (`UdpSocketPool.jvm.kt`) |
| Android slider crashes | Network calls on main thread | `Dispatchers.IO` + 100ms debounce everywhere |
| Single-bulb limitation | Hardcoded single-bulb state | `List<WizBulb>` keyed by MAC from the start |
| UDP cross-talk | Concurrent responses misattributed | Request/response `id` validation in protocol core |
| Coroutine leaks | Scopes never cancelled | `close()` propagation across repository/persistence/protocol; per-subscription jobs cancelled in Controls service |
| ColorWheel drag jank | ~1480 HSV computations per drag frame | Rasterized once per size via `drawWithCache` + `ImageBitmap` |
| Stale platform surfaces | Reading repository before init | `awaitReady()` gate in tile/controls/widget |

---

## 8. Build & Run

Run via `cmd.exe` from WSL (see CLAUDE.md for JAVA_HOME specifics):

```bash
# Validation gate — run before every commit
gradlew.bat :composeApp:compileDebugKotlin :composeApp:jvmTest

# Android
gradlew.bat :composeApp:assembleDebug
gradlew.bat :composeApp:assembleRelease      # R8 minified

# Desktop
gradlew.bat :composeApp:run
gradlew.bat :composeApp:packagePortableRelease

# Mock bulb (end-to-end UDP testing without hardware)
go run tools/mock-wiz/main.go
```

Tests: `kotlin-test` in `commonTest`, run through `jvmTest`. Standards (naming, required coverage paths) in `.specs-fire/standards/testing-standards.md`. Usually no Android device is attached — flag on-device verification steps as pending rather than skipping them silently.

---

## 9. File & Module Layout (actual)

```
composeApp/src/
├── commonMain/kotlin/com/rtapps/bulbous/
│   ├── App.kt                       # Root composable, hazeSource, navigation
│   ├── di/AppModule.kt              # Koin module (single BulbRepository)
│   ├── model/                       # WizBulb, WizHome, Room, AppSettings, WizMessages, constants
│   ├── network/                     # UdpSocket/UdpSocketPool (expect), RateLimiter, WifiManager (expect)
│   ├── protocol/                    # BulbousProtocol, WizMessageCodec, core/ (discovery, control, protocol core)
│   ├── repository/                  # BulbRepository + collaborators, BulbActionsFacade, core/ (persistence, storage)
│   ├── ui/
│   │   ├── components/              # BulbousSwitch/Slider, OneUiDialog, ColorWheel, BulbCard, ...
│   │   ├── screens/                 # Luces, BulbControl (+control/), Manage (+manage/), Settings, Onboarding, Scanning
│   │   └── theme/                   # Theme, ExtendedColors, Shapes, Spacing
│   ├── util/                        # AppLogger (expect), HttpLogServer (expect, debug-gated), haptics, error handling
│   └── viewmodel/                   # BulbViewModel, DiscoveryController, HomeRoomController, ThemeViewModel
├── commonMain/composeResources/     # Shared strings (values + values-es), drawables, fonts
├── commonTest/kotlin/com/rtapps/bulbous/
│   ├── protocol/                    # WizMessageCodecTest
│   ├── repository/                  # BulbRepositoryTest, BulbActionsFacadeTest, HomeAutoSwitcherTest, fakes
│   └── util/                        # MemoryLogStorageTest
├── androidMain/kotlin/com/rtapps/bulbous/
│   ├── BulbousApplication.kt, MainActivity.kt
│   ├── controls/, tile/, widget/    # Platform surfaces (section 5)
│   ├── di/, network/, repository/core/, util/   # actual implementations
│   └── res/                         # values + values-es strings, icons, widget XML
└── jvmMain/kotlin/com/rtapps/bulbous/
    ├── main.kt, BulbousTray.kt
    └── di/, network/, repository/core/, util/   # actual implementations

baselineprofile/                     # Baseline-profile generator (needs device/emulator)
tools/mock-wiz/main.go               # Go mock bulb: UDP 38899, registration/getPilot/setPilot
docs/design/                         # One UI design kit + Bulbous redesign spec (canonical tokens)
.specs-fire/                         # FIRE workflow: intents/, standards/ (constitution, coding, testing), runs/
```

---

## 10. Reference Links

### WiZ Protocol
- [pywizlight](https://github.com/sbidy/pywizlight) — Most complete Python reference
