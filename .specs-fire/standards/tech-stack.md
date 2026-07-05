# Tech Stack

## Overview

WiZ smart-bulb LAN controller built with Kotlin Multiplatform + Compose Multiplatform, targeting Android (`androidMain`) and Windows desktop (`jvmMain`) from one shared `commonMain` codebase. No backend, no cloud — pure local UDP control.

## Core Technologies

### Language

**Primary**: Kotlin
**Version**: 2.3.21 (see `gradle/libs.versions.toml` `kotlin`)

### Framework

**Framework**: Compose Multiplatform
**Version**: 1.11.0 (`composeMultiplatform` in version catalog)
**Rationale**: Single Compose UI codebase shared across Android and JVM desktop; avoids duplicating screens per platform.

### Runtime

**Runtime**: JVM (Android Runtime on-device; standard JVM 11 bytecode target on desktop)
**Version**: `jvmTarget = JVM_11` for both `androidTarget` and `jvm` compiler options (`composeApp/build.gradle.kts`)

## Data Layer

### Database

**Type**: No SQL database. Lightweight key-value / file persistence only.
**Persistence**: `BulbStorage` expect/actual — `SharedPreferences` on Android, a JSON file (via `FileBulbStorage`) on JVM desktop.

### ORM / Data Access

**Tool**: None (no ORM). Direct `kotlinx-serialization-json` (1.11.0) for protocol payloads and storage serialization.
**Rationale**: Data volume is a handful of bulb records; a database would be pure overhead.

### Caching

In-memory `StateFlow` in `BulbRepository` is the single source of truth at runtime; persistence layer is a write-through cache across restarts. No separate caching layer.

## Networking

**Style**: Raw UDP sockets — NOT HTTP/REST, NOT ktor, NOT any network library. The WiZ protocol is JSON-over-UDP.

- Command port **38899** (send `setPilot`/`getPilot`/discovery); heartbeat/listen port **38900** (bulbs broadcast `syncPilot`).
- Transport: `expect class UdpSocket` (commonMain) with `.android.kt` / `.jvm.kt` actuals wrapping `java.net.DatagramSocket`; pooled via `UdpSocketPool` (expect/actual, extends `BaseUdpSocketPool`).
- No authentication in the protocol itself — inherent to WiZ LAN devices, not a gap to close.
- Windows requires multi-NIC broadcast (enumerate all `NetworkInterface`s) — single default-route broadcast misses bulbs on secondary adapters.

## Frontend

### UI Framework

**Framework**: Compose Multiplatform (Material3)
**Version**: `material3 = 1.10.0-alpha05` — **this is a pinned alpha; migrate to the first stable Material3 release compatible with Compose Multiplatform 1.11.x once available.** Track this in `TODO.md` until resolved.
**Icons**: `compose-materialIconsExtended` 1.7.3

### Styling

**Approach**: Centralized design tokens under `ui/theme/` (`Theme.kt`, `Shapes.kt`, `Spacing.kt`) implementing the "Calm + Glow" amber design language (Samsung One UI 8.5–inspired). Composables MUST consume tokens from this package — see `coding-standards.md`.

### State Management

**Solution**: `StateFlow` + Compose `collectAsState()`. `BulbViewModel` (commonMain, `androidx.lifecycle` 2.10.0 `ViewModel`) exposes repository state to screens; `ThemeViewModel` handles theme state the same way.

## Dependency Injection

**Tool**: Koin — **decided 2026-07-05**, rollout tracked by the `architecture-detox` intent (`introduce-koin-single-repository` work item). This is the standing direction for all new code, even before the migration work item lands.

- One Koin module (`commonMain/di/AppModule.kt`) provides singles for `BulbousProtocol`, `BulbStorage` (platform module), `BulbStoragePersistenceAdapter`, and `BulbRepository`.
- Exactly ONE `BulbRepository` instance per process — never construct it directly in `Application.onCreate`, `jvmMain/main.kt`, or as a ViewModel fallback default. Resolve via Koin (`KoinComponent`/`inject()`) everywhere, including Android extras (TileService, ControlsService, Glance widget actions).
- No other DI framework (no Dagger/Hilt) — this is a KMP project; Koin is chosen specifically for multiplatform support without codegen.

## Infrastructure

### Hosting / CI/CD

N/A — client-only app distributed as an Android APK and a Windows desktop package (`jpackage`/`packageMsi`). No server component. GitHub Actions CI was removed (`remove-github-ci` intent); no automated pipeline. Validation is local (`./gradlew.bat` tasks) before direct commits to `main`. Containerization not applicable.

## Development Tools

### Package Manager

**Manager**: Gradle version catalog (`gradle/libs.versions.toml`) — all dependency versions are pinned there, not inline in build scripts.

### Build Tool

**Tool**: Gradle 8.x with Android Gradle Plugin 8.9.1, Kotlin Multiplatform plugin, Compose Multiplatform plugin, Kotlin Serialization plugin. Invoke via `./gradlew.bat` on Windows.

### Linting / Formatting

No dedicated linter/formatter (e.g. ktlint/detekt) configured in this repo today. Follow the naming and structure rules in `coding-standards.md` manually; do not introduce a formatter config without an explicit work item.

## Key Dependencies (from `gradle/libs.versions.toml`)

| Dependency | Version | Purpose |
|-----------|---------|---------|
| `org.jetbrains.compose` (composeMultiplatform) | 1.11.0 | Shared Compose UI (runtime, foundation, ui, resources) |
| `org.jetbrains.compose.material3` | 1.10.0-alpha05 | Material3 components (pinned alpha, see note above) |
| `org.jetbrains.kotlin` | 2.3.21 | Language + compiler |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` / `-swing` | 1.10.2 | Coroutines (IO dispatcher for all network calls; `-swing` for desktop main-thread integration) |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | 1.11.0 | UDP protocol JSON + storage serialization |
| `org.jetbrains.kotlinx:kotlinx-datetime` | 0.7.1 | Timestamps |
| `androidx.lifecycle` (viewmodel-compose, runtime-compose) | 2.10.0 | ViewModel/lifecycle-aware state collection |
| `androidx.activity:activity-compose` | 1.13.0 | Android activity integration |
| `androidx.glance:glance-appwidget` / `glance-material3` | 1.1.1 | Compose-based home-screen widget |
| Koin (koin-core, koin-android, koin-compose) | latest stable at integration time | DI — being added by `architecture-detox` |

Explicitly **not** used: ktor or any other HTTP/network client library — the WiZ protocol is raw UDP only.

## Version Requirements

| Tool | Minimum Version | Recommended |
|------|-----------------|-------------|
| Kotlin | 2.3.21 | 2.3.21 (pinned in catalog) |
| Gradle / AGP | AGP 8.9.1 | Match `gradle/libs.versions.toml` |
| Android minSdk | 26 | 26 (TileService needs 24+, ControlsService needs 30+, widget prompt needs 33+) |
| Android compileSdk/targetSdk | 36 | 36 |
| JVM target | 11 | 11 |

---
*Adapted from specs.md - fabriqa.ai FIRE Flow template*
