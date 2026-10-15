# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

**Bulbous** — a multi-bulb WiZ smart-light controller built with Kotlin Compose Multiplatform, targeting **Android** and **Desktop/JVM (Windows)**. Bulbs are controlled over the local LAN via a reverse-engineered **UDP + JSON** protocol (command port 38899, heartbeat port 38900) — no cloud, no authentication (by protocol design, not a bug). The complete protocol reference (methods, `setPilot` params, scene IDs, error codes) lives in `docs/wiz-protocol.md`; the conventions and invariants are in `AGENTS.md`.

## Build environment (critical)

The repo lives on `/mnt/c` and is developed from **WSL against the Windows toolchain**. Run Gradle through `cmd.exe` (WSL's own JDK is 25 — newer than Gradle 9.5.1 supports — and Android builds want the JBR):

```bash
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat <tasks> --console=plain"
```

- No space before `&&`, and avoid escaped inner quotes (cmd mangles them into task names).
- `gradlew` is committed LF + executable via `.gitattributes` so Linux (CI runners) runs it directly; `gradlew.bat` stays CRLF.
- **Android builds**: Android Studio JBR (path above) works.
- **Desktop packaging** (`createReleaseDistributable`, `packageMsi`, `suggestRuntimeModules`) needs jpackage, which JBR **lacks** — use the full JDK at `%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2`. The daemon and configuration cache pin the old JVM: run `gradlew --stop` first (add `--no-configuration-cache` if the wrong JDK persists).
- Usually **no device is attached** (`adb devices` empty). On-device steps must be flagged as pending, never silently skipped.
- R8/lint emit "R8: An error occurred when parsing kotlin metadata" warnings with Kotlin 2.4.21 (R8 8.13.19 knows Kotlin 2.3) — noise on minified release builds; judge by the build result.

## Commands

```bash
# Validation gate (run before every commit — per project constitution)
gradlew.bat :composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest

# Single test class
gradlew.bat :composeApp:jvmTest --tests "com.rtapps.bulbous.repository.BulbRepositoryTest"

# Desktop compile check / run
gradlew.bat :composeApp:compileKotlinJvm
gradlew.bat :composeApp:run

# Android APKs
gradlew.bat :composeApp:assembleDebug
gradlew.bat :composeApp:assembleRelease   # R8 minified + resource shrinking

# Desktop distribution
gradlew.bat :composeApp:packagePortableRelease   # portable ZIP (release, ProGuard)
gradlew.bat :composeApp:packageMsi               # needs full JDK, see above

# Compose compiler skippability/recomposition reports (opt-in)
gradlew.bat :composeApp:compileDebugKotlin -PcomposeReports   # → build/compose_reports

# Mock WiZ bulb for end-to-end UDP testing without hardware.
# Terminal 1: fake bulb(s) on UDP 38899 (-n N for N bulbs; echoes the request id,
# so the protocol's response-id cross-talk guard accepts the replies).
go run tools/mock-wiz/main.go

# Terminal 2: the desktop app discovers on startup and logs "Found bulbs | Context: count=N";
# the mock appears in the bulb list. (Skipped in onboarding mode — tap Scan there instead.)
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat :composeApp:run"
```

Tests are `kotlin-test` in `composeApp/src/commonTest`, executed via `jvmTest` (the primary local gate; CI runs these same two tasks on every push). Test names use backtick-quoted sentences: `` `toggleBulb rolls back optimistic state on network failure`() ``. Fakes live alongside tests (`FakeBulbousProtocol`, `FakeBulbPersistence`).

## Architecture

Two Gradle modules: `:composeApp` (the KMP app) and `:baselineprofile` (androidx.baselineprofile test module; generating profiles needs a device/emulator). Package root is `com.rtapps.bulbous`. Almost everything lives in `commonMain`; `androidMain`/`jvmMain` hold `actual` implementations and platform surfaces.

Layering in `commonMain` (bottom-up):

- **`network/`** — `UdpSocket` + `UdpSocketPool` (expect/actual), `RateLimiter`, `WifiManager`. All I/O on `Dispatchers.IO`; UDP is lossy so commands retry; slider changes are debounced (~100ms). On JVM, discovery must broadcast on **all** NICs (Windows multi-adapter), with the NIC enumeration cached.
- **`protocol/`** — `WizMessageCodec` (JSON encode/decode, pure — well tested), `BulbousProtocol`, and `protocol/core/` (`BulbousDiscovery`, `BulbousBulbControl`, `BulbousProtocolCore`). Response `id` validation prevents UDP cross-talk.
- **`repository/`** — `BulbRepository` is the state owner (`StateFlow<List<WizBulb>>`) but is deliberately decomposed into collaborators: `DiscoveryCoordinator`, `BulbRefresher`, `BulbCrudOperations`, `GlobalActionExecutor`, `HomeRoomManager`, `HomeAutoSwitcher` (Wi-Fi-based home switching), `RoomVirtualBulb` (pure aggregation). `repository/core/` holds persistence (`BulbStorage` expect/actual + adapter). **`BulbActionsFacade`** is the single place where active-home + `!isHidden` visibility filtering happens — all Android platform surfaces consume it; never re-derive that filter locally.
- **`viewmodel/`** — `BulbViewModel` delegates to `DiscoveryController` and `HomeRoomController` (plain classes closing over `viewModelScope`, not Koin-managed).
- **`ui/`** — Compose screens + shared components. Theme is token-driven: `Theme.kt` (`MaterialExpressiveTheme` + expressive `MotionScheme`, M3 baseline color scheme, `LocalReduceMotion`), `ExtendedColors.kt` (`BulbousTheme.colors`, derived from the active `ColorScheme`), `Shapes.kt` (`BulbousShapes.card/dialog/pill/compact`), `Spacing.kt`. Use tokens, not literal colors/radii/dp. Shared controls (`BulbousSwitch`, `BulbousSlider`, `SquircleIconBox`) replace raw Material equivalents. The shell lives in `ui/shell/` (2 tabs Luces|Ajustes + center quick actions, Control/Manage pushed, the one root `ErrorSurface`); `App.kt` hosts the single `DialogHost` every `OneUiDialog` submits to — one dialog at a time, so never add a raw `AlertDialog`/`Dialog`.

**DI**: Koin — `di/AppModule.kt` (common) + `di/PlatformModule.android.kt` / `.jvm.kt`.

**Rooms** are virtual bulbs: `WizBulb.isRoom`, MACs prefixed `room_` (`WizBulb.ROOM_MAC_PREFIX`). Use `List<WizBulb>.physical()`/`.rooms()` extensions; commands fan out to members in parallel, and a bulb belongs to exactly one Room (settings key `rooms`; groups-era data is upgraded on load by `RoomsMigration`).

**Android surfaces** (`androidMain`): `MainActivity`, Quick Settings tile (`tile/BulbousTileService`), Device Controls (`controls/BulbousControlsService`), Glance widget (`widget/`). All await repository initialization (`awaitReady()`) before acting.

**Desktop** (`jvmMain`): `main.kt` + `BulbousTray` system tray; window close hides to tray rather than exiting.

## Conventions (from `.specs-fire/standards/constitution.md` and `AGENTS.md`)

- **Update `TODO.md` every run** — hard repo convention, not optional.
- **No emojis anywhere**: not in code, UI text, comments, commit messages, or docs.
- Commits: imperative subject, no Conventional Commits prefix, direct to `main` (no PR gate). Validate locally (compile + jvmTest gate) before committing. Don't push unless asked.
- Never silently rename persisted keys (SharedPreferences keys, JSON storage schema) — breaking storage changes need an explicit migration note.
- Debug/diagnostic servers (`HttpLogServer`) must stay gated behind debug builds or an explicit settings toggle.
- User-facing strings are localized: keep `values/strings.xml` + `values-es/strings.xml` (Android) and `composeResources/values(-es)/strings.xml` (common) in sync.
- The repo's FIRE work items (`.specs-fire/intents/`) are **legacy** — GitHub Issues is the tracker of record (see `docs/agents/issue-tracker.md`). Standards under `.specs-fire/standards/` remain in force. `AGENTS.md` is the detailed protocol/platform reference.
- Design references live in `docs/design/` (One UI design kit + redesign mockups) — historical: superseded for new work by `docs/adr/0001-m3-expressive-design-system.md` (full M3E).

## Agent skills

### Issue tracker

Issues live in this repo's GitHub Issues, via the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` + `docs/adr/` at the repo root. See `docs/agents/domain.md`.
