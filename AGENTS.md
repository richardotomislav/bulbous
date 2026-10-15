# AGENTS.md — Bulbous: WiZ Bulb Controller (Kotlin/Compose Multiplatform)

> **REQUIREMENT**: Before reading this document, YOU MUST read [TODO.md](./TODO.md) — it tracks the active work. Update it at every phase boundary: before a build starts, when it lands, and when a decision is recorded.

> **Purpose**: architecture, invariants, and platform integration for anyone working on this project. Wire-level protocol details live in [docs/wiz-protocol.md](./docs/wiz-protocol.md); past regressions in [docs/lessons.md](./docs/lessons.md). Build-environment specifics (WSL/Gradle/JDK quirks) live in [CLAUDE.md](./CLAUDE.md); repo-wide policies live in `.specs-fire/standards/constitution.md`.

> **IMPORTANT — Git**: Commit directly to `main` with imperative subject lines (e.g. "Fix background service startup"). No dev/master split, no PR gate. A single change goes straight to `main`; a multi-ticket build runs on an integration branch from per-ticket worktrees and merges to `main` once its tickets land (see `skill://bulbous-worktree-parallel-build`). Validate locally (`:composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest`) before committing. Do not push unless asked.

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

- `network/UdpSocket`, `network/UdpSocketPool` — `java.net.DatagramSocket` on both platforms; JVM adds all-NIC broadcast (`UdpSocketPool.jvm.kt`).
- `network/WifiManager` — SSID/BSSID access for home auto-switching.
- `repository/core/BulbStorage` — SharedPreferences on Android; `FileBulbStorage` (JSON file, JVM-only by location, not an `actual`) on desktop.
- `util/`: `AppLogger`, `HapticFeedback`, `Platform`, `TimeUtils`, `HttpLogServer`, `AppBackHandler`.

`-Xexpect-actual-classes` is enabled on both targets.

---

## 3. WiZ Protocol — Invariants + Reference Pointer

**Protocol reference** — [docs/wiz-protocol.md](./docs/wiz-protocol.md): transport, message format, method tables, `setPilot` parameters, scene IDs, discovery mechanics, error codes. Read it before changing anything under `protocol/`, adding or renaming a command parameter, or touching discovery.

### 3.1 Networking Rules (enforced in code — keep them intact)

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

**Regressions reference** — [docs/lessons.md](./docs/lessons.md): every regression this project already
paid for (discovery, threading, cross-talk, leaks, jank, stale surfaces, `%s` frames) with its root
cause and the fix that holds it. Read it before reworking discovery, networking, persistence or the
platform surfaces, and add a row when a new regression is fixed.

---

## 8. Build & Run

Run via `cmd.exe` from WSL (see CLAUDE.md for JAVA_HOME specifics):

```bash
# Validation gate — run before every commit
gradlew.bat :composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest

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
├── jvmTest/kotlin/com/rtapps/bulbous/
│   ├── lint/                        # ResourceLintTest (strings parity/placeholders, spacing tokens, file size)
│   └── repository/                  # storage + backup round-trip tests (real files)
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
docs/                                # wiz-protocol.md, lessons.md, redesign-brief.md, adr/, design/ (historical)
.specs-fire/                         # FIRE workflow: intents/, standards/ (constitution, coding, testing), runs/
```


