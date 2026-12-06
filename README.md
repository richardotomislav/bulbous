# Bulbous

A local-first multi-bulb smart-light controller for **Android** and **Windows desktop** that works with WiZ bulbs, built with Kotlin Compose Multiplatform. Bulbs are discovered and driven directly over the LAN using the reverse-engineered WiZ UDP + JSON protocol (port `38899`) — no cloud dependency, no account, no authentication layer.

> Bulbous is an independent, unofficial open-source project. It is not affiliated with, endorsed by, or sponsored by WiZ or Signify.

## Try it without hardware (2 commands)

Bulbous ships with an in-memory Go mock server (`tools/mock-wiz`) that speaks the WiZ UDP protocol on port `38899`.

1. Start one or more simulated bulbs in a terminal (requires Go):

```bash
go run tools/mock-wiz/main.go -n 3
```

2. Launch the desktop app in a second terminal (requires JDK 21):

```bash
./gradlew :composeApp:run
```

On Windows PowerShell/CMD, substitute `.\gradlew.bat` for `./gradlew`. Run discovery in the app and the mock bulbs appear immediately with independent power, dimming, color, temperature, and scene state.

## Features

- **Shared Kotlin Multiplatform core**: Protocol codec, UDP discovery, state management, and Material 3 Expressive UI live in `commonMain` and run on both Android and JVM desktop.
- **Homes and Rooms**: Group bulbs into Homes (network locations that auto-switch by Wi-Fi) and Rooms (virtual bulbs that fan commands out to their member bulbs).
- **Resilient local UDP networking**: Automatic retries, per-bulb rate limiting, request-ID cross-talk guards, all-NIC broadcast discovery on desktop, and optimistic UI updates with rollback on failure.
- **Android platform surfaces**: Glance home-screen widget, Quick Settings tile, Android Device Controls (`ControlsProviderService`), and app-side exact-alarm schedules and timers.
- **Windows desktop integration**: System tray icon with per-bulb quick controls and jlink-packaged portable/MSI release builds.
- **Production hardening**: R8 + resource shrinking on Android, ProGuard optimization on desktop, Android baseline profiles (`:baselineprofile`), and full English + Spanish localization.

## Architecture

The project is split into two Gradle modules:

- `:composeApp` — the KMP application targeting Android (`androidMain`) and JVM Desktop (`jvmMain`), with shared code in `commonMain`.
- `:baselineprofile` — Android startup-profile generator.

```text
composeApp/src/
├── commonMain/kotlin/com/rtapps/bulbous/
│   ├── di/            # Koin dependency graph
│   ├── model/         # Domain models (WizBulb, WizHome, Room, schedules, wire payloads)
│   ├── network/       # expect/actual UdpSocket, UdpSocketPool, RateLimiter, WifiManager
│   ├── protocol/      # BulbousProtocol, WizMessageCodec
│   ├── repository/    # BulbRepository, discovery, schedules, effects, backup
│   ├── ui/            # Material 3 Expressive screens, components, shell, theme
│   └── viewmodel/     # BulbViewModel, DiscoveryController, HomeRoomController
├── androidMain/       # Android entry point, Glance widget, QS tile, Device Controls, actuals
├── jvmMain/           # Desktop entry point, system tray, file storage, actuals
├── commonTest/        # Protocol codec, repository, schedule, rate-limiter, and UI state tests
└── jvmTest/           # Storage round-trip, resource lint, and layout tests

tools/mock-wiz/        # Zero-hardware Go WiZ UDP simulator
docs/                  # Protocol reference, glossary, and ADRs
```

Platform boundaries use Kotlin `expect`/`actual` for UDP sockets (with all-NIC broadcast on JVM), Wi-Fi state, persistence (SharedPreferences on Android, JSON files on JVM), haptics, and logging.

## Build and test

**Prerequisites:** JDK 21 (Temurin or Android Studio JBR for Android builds; a full JDK 21 with `jpackage` for desktop installers) and Android SDK for Android targets.

```bash
# Run the desktop app
./gradlew :composeApp:run

# Build the Android debug APK
./gradlew :composeApp:assembleDebug

# Run the JVM + common unit test suite
./gradlew :composeApp:jvmTest

# Full CI validation gate (Android Kotlin compile, Android resources, JVM tests)
./gradlew :composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest
```

On Windows, replace `./gradlew` with `.\gradlew.bat`.

## Documentation

| Document | Contents |
|---|---|
| [docs/wiz-protocol.md](./docs/wiz-protocol.md) | Reverse-engineered WiZ UDP/JSON wire protocol reference |
| [docs/GLOSSARY.md](./docs/GLOSSARY.md) | Domain terminology (Bulb, Room, Home, Schedule, etc.) |
| [docs/adr/](./docs/adr/) | Architecture Decision Records (M3 Expressive design system, local-only schedules) |

## License

Bulbous is licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](./LICENSE) for the full text and [NOTICE](./NOTICE) for third-party attributions (`pywizlight` scene ID reference and the Hanken Grotesk font).

Bulbous is an independent, unofficial open-source project. It is not affiliated with, endorsed by, or sponsored by WiZ or Signify.
