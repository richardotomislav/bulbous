# AGENTS.md - Bulbous (WiZ bulb controller)

Single source of truth for anyone working on this repo: architecture, invariants,
standards, tests, tracker and build. Every other document is reference material
under `docs/` (index at the end).

> **Read [TODO.md](./TODO.md) first** - it holds the active work. Update it at phase
> boundaries: before a build starts, when it lands, when a decision is recorded.

---

## 0. Ground rules

- **Git**: commit directly to `main`, imperative subject line ("Fix background service
  startup"), no Conventional Commits prefix, no body paragraphs. No PR gate. **Commit
  only when asked, push never unless asked.**
- **Gate before every commit**: `:composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest`.
- **No emojis anywhere** - not in code, UI text, comments, docs, commit messages.
- **No hardcoded user-visible text**: Compose Resources, EN + ES in sync (see 8.3).
- **Never silently rename persisted keys** (SharedPreferences keys, JSON storage schema) -
  breaking storage changes need an explicit migration note.
- **Debug/diagnostic servers** (`HttpLogServer`) stay gated behind debug builds or an
  explicit settings toggle.
- Usually **no Android device is attached** - flag on-device verification as pending,
  never skip it silently.

---

## 1. Project

**Bulbous** (`com.rtapps.bulbous`) is a multi-bulb WiZ smart-light controller for
**Android** and **Windows desktop**, built with Kotlin Compose Multiplatform. Bulbs are
controlled over the local LAN through a reverse-engineered **UDP + JSON** protocol - no
cloud, no authentication (by protocol design, not a bug). WiZ has no auth anywhere; the
app therefore adds none.

| Platform | UI | Platform surfaces |
|---|---|---|
| Android | Jetpack Compose | Quick Settings tile, Device Controls, Glance home-screen widget |
| Windows | Compose Desktop (JVM) | Tray icon with per-bulb menu |

Core features: multi-bulb control keyed by MAC; **Homes** (network locations, auto-switched
by Wi-Fi) and **Rooms** (virtual bulbs fanning commands out to members); shared
protocol/discovery/state/UI in `commonMain`; resilient networking (retries, rate limiting,
all-NIC broadcast, optimistic updates with rollback). Vocabulary: [docs/GLOSSARY.md](./docs/GLOSSARY.md).

---

## 2. Stack

Two Gradle modules: `:composeApp` (the KMP app) and `:baselineprofile` (startup-profile
generator; needs a device/emulator).

| Component | Version |
|---|---|
| Kotlin | 2.4.21 |
| AGP | 8.13.2 |
| Gradle | 9.5.1 |
| Compose Multiplatform | 1.11.1 |
| material3 (M3 Expressive) | 1.11.0-alpha07 |
| AndroidX lifecycle (JetBrains) | 2.10.0 |
| kotlinx-coroutines | 1.11.0 (+ `-jdk9` for Controls `Flow.asPublisher`) |
| kotlinx-serialization-json | 1.11.0 |
| Koin | 4.2.2 |
| Glance | 1.2.0 |
| haze (backdrop blur) | 1.7.2 |
| Android SDK | min 26 / target 36 / compile 36 |

Authoritative list: `gradle/libs.versions.toml`.

**Ceilings (upgraded 2026-10-14, ticket #3)**: the 2026 Compose family (CMP 1.12+ /
material3 1.5+ / lifecycle 2.11 / haze 2) declares `minAndroidGradlePluginVersion=9.1`
and `minCompileSdk=37`; AGP 9 in turn drops KMP compatibility with
`com.android.application` in a single module, so AGP 8.13.2 + Gradle 9.5.1 is the newest
toolchain this module layout supports. Gradle 9.6+ is blocked too (it removed the
`InternalProblems` API AGP 8.x uses).

**Known trap**, re-tested on material3 1.11.0-alpha07 and 1.12.0-alpha03: an overflowing
`ButtonGroup` measured with an exact-width constraint (`Modifier.fillMaxWidth()`) throws
`IllegalArgumentException: maxWidth must be >= than minWidth` inside `ModalBottomSheet`
(`ButtonGroupMeasurePolicy.measure`). Guard (ticket #15): bottom sheets ship without
`ButtonGroup` at all - the quick-actions sheet uses plain buttons and rows. Revisit only
once an upgraded library line is re-tested against it.

Release builds: R8 + resource shrinking on Android (`composeApp/proguard-rules.pro`);
ProGuard-optimized desktop release with a jlink-trimmed JRE.

### 2.1 expect/actual

Platform splits use `expect`/`actual` with suffixed files: `Foo.kt` in `commonMain`,
`Foo.android.kt` / `Foo.jvm.kt` in the platform source sets. `-Xexpect-actual-classes` is on
for both targets. Current boundaries: `network/UdpSocket`, `network/UdpSocketPool` (JVM adds
all-NIC broadcast), `network/WifiManager`, `repository/core/BulbStorage` (SharedPreferences
on Android; `FileBulbStorage` is JVM-only by location, not an `actual`), and in `util/`:
`AppLogger`, `HapticFeedback`, `Platform`, `TimeUtils`, `HttpLogServer`, `AppBackHandler`.

---

## 3. WiZ protocol - invariants

Wire reference (transport, message format, method tables, `setPilot` params, scene IDs,
discovery mechanics, error codes): [docs/wiz-protocol.md](./docs/wiz-protocol.md). Read it
before touching `protocol/`, renaming a command parameter, or changing discovery. Port
38899 (commands) / 38900 (heartbeat).

Networking rules enforced in code - keep them intact:

- **Retries**: UDP is lossy; commands retry with intervals until a response arrives.
- **Rate limiting**: `network/RateLimiter` guards command floods; the check runs BEFORE
  encode/socket work in `sendCommand`.
- **Throttling**: slider changes are debounced (~100ms); responsive post-control polls are
  debounced per-MAC.
- **Threading**: ALL network I/O on `Dispatchers.IO`. Android throws
  `NetworkOnMainThreadException` otherwise.
- **Timeout**: 2-5s before declaring a bulb unreachable.
- **Refresh economics**: periodic refresh polls only physical, non-hidden bulbs (1
  `getPilot` per bulb steady-state; `getSystemConfig` only when capabilities are missing).
  No-op refreshes skip emission and persistence.
- **Reachability is evidence, not inference**: a failed read marks a bulb offline only when
  it is evidence about the bulb - an unanswered request (`WizError.NoAnswerError`) on a
  network this phone shares with the bulb (`BulbReachability`). A send the OS refused
  (Android 17 answers `EPERM` to a background local-network send), no route, or a phone on
  mobile data/another Wi-Fi leaves the last known state alone. Unknown is not offline: the
  offline notice reads that state as "needs attention", so a fabricated mark becomes a false
  "Bulb not responding" for every bulb.

---

## 4. Architecture (`commonMain`)

Paths relative to `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/`.

### 4.1 Models (`model/`)
`WizBulb.kt` - the central entity, `@Immutable`, all-`val` (the repository is
copy-on-write): `alias`, `homeId`, `isHidden`, `isRoom`. Rooms are virtual bulbs whose MAC
starts with `WizBulb.ROOM_MAC_PREFIX` (`"room_"`); use `List<WizBulb>.physical()` /
`.rooms()` instead of string checks. Also `WizMessages.kt` (DTOs), `WizHome.kt`, `Room.kt`,
`AppSettings.kt`, `WizError.kt`, `BulbousConstants.kt` (named constants - no magic numbers).

### 4.2 Protocol (`protocol/`)
`WizMessageCodec.kt` (pure JSON encode/decode, the most heavily tested unit),
`BulbousProtocol.kt` (public facade), and `protocol/core/`: `BulbousDiscovery` (broadcast +
subnet scan), `BulbousBulbControl` (setPilot/getPilot), `BulbousProtocolCore` (send/receive
with id validation - response id mismatch is discarded, it prevents UDP cross-talk).

### 4.3 State (`repository/`)
`BulbRepository` owns `StateFlow<List<WizBulb>>` but is deliberately decomposed; do not grow
it back into a god class.

| Collaborator | Responsibility |
|---|---|
| `DiscoveryCoordinator` | discover + refresh-by-IP |
| `BulbRefresher` | single-bulb refresh with discovery fallback |
| `BulbCrudOperations` | add/update/remove/clear |
| `GlobalActionExecutor` | toggleAll / setGlobal* fanout |
| `HomeRoomManager` | home/Room CRUD |
| `HomeAutoSwitcher` | Wi-Fi (BSSID/SSID) home switching with backoff |
| `RoomVirtualBulb` | pure Room-state aggregation |
| `BulbActionsFacade` | THE single place for active-home + `!isHidden` filtering |

Patterns to preserve: optimistic updates with exact-snapshot rollback
(`withOptimisticUpdate`), single-lock state mutation (`BulbStateManager`),
`applyToRoomOrBulb` fanout helper, and a repository-owned 300ms responsive poll after
control actions (the ViewModel must NOT schedule its own refreshes).

`repository/core/`: `BulbPersistence`, `BulbStateManager`, `BulbStorage` (expect),
`BulbStoragePersistenceAdapter`, `RoomsMigration` (the settings read path: accepts the
groups-era `"groups"` key and `group_`-prefixed Room ids and upgrades them on load - the
only place legacy vocabulary may appear).

### 4.4 ViewModel (`viewmodel/`)
`BulbViewModel` is a thin delegation layer over `DiscoveryController` and
`HomeRoomController` (plain classes built inline - not Koin-managed, they close over
`viewModelScope`). `ThemeViewModel` handles theme state.

### 4.5 DI (`di/`)
Koin: `AppModule.kt` in common, `PlatformModule.android.kt` / `PlatformModule.jvm.kt` per
platform. ONE `BulbRepository` singleton - never construct repositories ad hoc.

### 4.6 UI (`ui/`)
Design system v2 - Material 3 Expressive (canonical decision:
[docs/adr/0001](./docs/adr/0001-m3-expressive-design-system.md); the One UI 8.5 "Calm+Glow"
spec in `docs/design/` is historical).

- `ui/theme/` - `Theme.kt` (`MaterialExpressiveTheme`, expressive `MotionScheme`, M3
  baseline scheme, app typeface, `LocalReduceMotion`), `ExtendedColors.kt`
  (`BulbousTheme.colors`: ink2/ink3/chip/glow/statusOnline/statusOffline, derived from the
  active `ColorScheme`), `Shapes.kt` (`BulbousShapes.card/dialog/pill/compact` + squircle),
  `Spacing.kt`. Use tokens, never literal colors/radii/spacing.
- `ui/shell/` - `AppShell.kt` (2 tabs Luces | Ajustes + center quick-actions button;
  Control/Manage are pushed routes and the bottom bar leaves the screen while one shows),
  `QuickActionsSheet.kt`, `ShellNav.kt`, `ErrorSurface.kt` (the one root-level error banner,
  in the layout flow so it never covers actions).
- `ui/components/` - shared controls that replace raw Material equivalents:
  `BulbousSwitch`, `BulbousSlider`/`BulbousGradientSlider`/`BrightnessSliderControl`,
  `SquircleIconBox`, `SceneTileGrid`, `ColorWheel` (rasterized once per size via
  `drawWithCache` - keep it that way, it was the worst UI hotspot), `ScreenHeader` (the one
  header for pushed screens, back button + title + optional trailing action).
- **Dialogs**: everything goes through `OneUiDialog` (real backdrop blur via haze; `App.kt`
  is the `hazeSource` and the only `hazeEffect` consumer), which submits itself to the
  app's single `DialogHost` (`ui/components/DialogHost.kt`, rendered once from `App.kt`) -
  one dialog at a time, a second request replaces the first. Never add a raw
  `AlertDialog`/`Dialog`.
- `ui/screens/` - `LucesScreen`, `BulbControlScreen` (+ `control/`), `ManageScreen` (+
  `manage/`), `SettingsScreen`, `OnboardingScreen`, `ScanningScreen`.
- Strings: localized EN + ES in `composeResources/values(-es)/strings.xml`.

---

## 5. Android surfaces (`androidMain`)

All surfaces resolve dependencies via Koin and await repository readiness
(`BulbActionsFacade.awaitReady()`) before acting - never read `bulbs.value` before
initialization completes.

| Surface | Class | Notes |
|---|---|---|
| Quick Settings tile | `tile/BulbousTileService` | Multi-bulb dialog (localized), toggle-all |
| Device Controls (API 30+) | `controls/BulbousControlsService` | `ToggleTemplate`/`RangeTemplate`; uses kotlinx-coroutines-jdk9 `Flow.asPublisher()` collected on the service scope - do NOT hand-roll Flow to Publisher adapters |
| Home-screen widget | `widget/BulbousWidget` (Glance) + `BulbousWidgetReceiver`, `ToggleBulbAction`, `RefreshAction`, `WidgetUpdater` | Repository subscription gated on `hasWidgets()` via `onEnabled`/`onDisabled` |
| App entry | `BulbousApplication` (Koin init, logger `appContext`), `MainActivity` (held via `WeakReference`, never a static strong ref) | |

**Permissions** (keep minimal):

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.VIBRATE" />
```

`CHANGE_WIFI_MULTICAST_STATE` was deliberately removed (no MulticastLock exists) - do not
re-add it without one.

**Visibility rule**: platform surfaces must NOT re-derive
`bulbs.filter { it.homeId == activeHomeId && !it.isHidden }` locally - that filter lives only
in `BulbActionsFacade`.

---

## 6. Desktop (`jvmMain`)

- `main.kt` - entry point (`com.rtapps.bulbous.MainKt`), Koin init, HiDPI setup
  (`sun.java2d.dpiaware=true` for multi-monitor scaling), loads persisted bulbs on launch.
- `BulbousTray.kt` - tray with per-bulb toggle menu (`TrayBulbEntry` projection +
  `distinctUntilChanged` so the menu rebuilds only on real change). Window close hides to
  tray; Exit quits (and must run `repository.close()`).
- `FileBulbStorage.kt` - JSON persistence in the user app-data directory, all I/O on
  `Dispatchers.IO` (first-frame jank fix - keep it off the main thread).
- **Packaging**: `packagePortableRelease` (ZIP), `packageMsi`. Needs a full JDK with
  jpackage - Android Studio JBR lacks it (see 11). The trimmed JRE modules come from
  `:composeApp:suggestRuntimeModules` - re-run it after adding dependencies that touch new
  JDK modules.

---

## 7. Lessons

[docs/lessons.md](./docs/lessons.md) - every regression this project already paid for
(discovery, threading, cross-talk, leaks, jank, stale surfaces, `%s` frames) with root cause
and the fix that holds it. Read it before reworking discovery, networking, persistence or a
platform surface, and add a row when a new regression is fixed.

---

## 8. Coding standards

### 8.1 Naming and files
- Root package `com.rtapps.bulbous`, mirrored per source set.
- Domain types use the **Bulbous** prefix (`BulbousProtocol`, `BulbousTileService`), not the
  legacy `Wiz` prefix - the rename is deliberate; do not reintroduce `Wiz*` names. Existing
  `Wiz*` names (`WizBulb`, `WizMessageCodec`, `WizError`, `WizHome`) are the model layer and
  stay as they are.
- Class names match file names (`BulbRepository` in `BulbRepository.kt`): PascalCase
  classes/composables, camelCase functions/properties, `SCREAMING_SNAKE_CASE` top-level
  `const val`.
- Platform file suffixes: `.android.kt` / `.jvm.kt`. Never mix platform logic into a
  common-suffixed file.

### 8.2 Theming and UI values
Never hardcode user-visible strings, colors, shapes, or spacing dp in a composable. Strings
go through `Res.string.<key>`; colors through `MaterialTheme.colorScheme.*` or
`BulbousTheme.colors`; shapes through `BulbousShapes`; spacing through `Spacing`. A new
visual constant is added to the theme first, then referenced - no one-off inline values.
Component anatomy dimensions (icon sizes, borders) stay literal.

### 8.3 Strings
Every key exists in **both** `composeResources/values/strings.xml` and
`values-es/strings.xml` (and both `androidMain/res/values(-es)/strings.xml` sets). A key on
one side only is a bug. Placeholders use `stringResource(Res.string.foo, arg)` - never
manual concatenation, never bare `%s`/`%d` (CMP substitutes only positional placeholders;
`ResourceLintTest` fails the build on that).

### 8.4 Errors
`Result<T>` for anything that can fail (network, storage, parsing); no unchecked exceptions
across repository -> viewmodel -> UI. Every `catch` in a `suspend` function MUST rethrow
`CancellationException` before handling others - swallowing it breaks structured concurrency
and leaks scopes. Optimistic updates carry a rollback path through one shared helper, never
copy-pasted per call site. Failures that reach the UI go through `FailureText` to a localized
reason.

### 8.5 Logging
`AppLogger` (expect/actual) - never `println`/`System.out`. Log protocol send/receive
failures, discovery timeouts, repository state-transition errors and uncaught service
callback exceptions. Never log full UDP payloads at info level in release, nor persisted
content that resembles user data.

### 8.6 Anti-patterns

- More than one `BulbRepository` in the process (duplicates polling loops and persistence).
- String-prefix type checks (`mac.startsWith("group_")`) - use `isRoom`/`physical()`/`rooms()`.
- Copy-pasted fanout or optimistic-update logic - extract a collaborator.
- God classes: when a file balloons (repository/viewmodel/screen files have hit 800-1600
  lines), decompose into `core/` collaborators. `ResourceLintTest` fails source files over
  700 lines under `ui/screens` and `repository`.
- Global static singletons (`Application.instance.repository`) - Koin only.

---

## 9. Testing

`kotlin-test` in `composeApp/src/commonTest`, executed through `jvmTest` (the primary local
gate; CI runs the same tasks). No coverage tool; coverage is judged by whether the critical
paths have direct cases. Fakes are hand-written (`FakeBulbousProtocol`, `FakeBulbPersistence`)
- no mocking framework, keep `commonTest` dependency-free.

Test names are backtick-quoted sentences:
`` `toggleBulb rolls back optimistic state on network failure`() ``.

Critical paths that must have cases: protocol message construction (`setPilot`, `getPilot`,
`registration`, `pulse`) and response parsing (malformed/partial JSON, WiZ error codes
-32700..-32603); repository state transitions (discovery merge, toggle, optimistic rollback,
Room fanout, refresh merge preserving `isHidden`); persistence round-trip against a fake
`BulbStorage`; the lint guards in `jvmTest` (`ResourceLintTest`: string parity, placeholders,
spacing tokens, file size; contrast tokens assert AA in both schemes).

Live integration without hardware: `go run tools/mock-wiz/main.go` (UDP 38899, `-n N` bulbs,
echoes the request id so the cross-talk guard accepts replies).

```bash
# single class
gradlew.bat :composeApp:jvmTest --tests "com.rtapps.bulbous.repository.BulbRepositoryTest"
```

---

## 10. Issue tracker

GitHub Issues via the `gh` CLI is the tracker of record - no work items are filed anywhere
else.

- Create: `gh issue create --title "..." --body "..."` (heredoc for multi-line).
- Read: `gh issue view <n> --comments`; list with `--json number,title,body,labels,comments`.
- Comment / label / close: `gh issue comment|edit --add-label|close`.
- Dependencies: GitHub native issue dependencies (`gh api ... /issues/<child>/dependencies/blocked_by`
  with the blocker's database id) are the canonical blocking representation; blockers all
  closed means unblocked.

**Triage labels**: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`,
`wontfix`.

---

## 11. Build and run (WSL against the Windows toolchain)

The repo lives on `/mnt/c`; WSL's own JDK 25 is newer than this Gradle line supports, so run
Gradle through `cmd.exe`:

```bash
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat <tasks> --console=plain"
```

- No space before `&&`; avoid escaped inner quotes (cmd mangles them into task names).
- `gradlew` is committed LF + executable via `.gitattributes` (Linux/CI runs it directly);
  `gradlew.bat` stays CRLF.
- **Android builds**: Android Studio JBR (path above).
- **Desktop packaging** (`createReleaseDistributable`, `packageMsi`, `suggestRuntimeModules`)
  needs jpackage, which JBR lacks: use the full JDK at
  `%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2`. The daemon and
  configuration cache pin the JVM - run `gradlew --stop` first, add
  `--no-configuration-cache` if the wrong JDK persists.
- R8/lint emit "error occurred when parsing kotlin metadata" warnings (R8 8.13.19 knows
  Kotlin 2.3, the build uses 2.4.21) - noise on minified release builds; judge by the result.

```bash
# gate (before every commit)
gradlew.bat :composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest

# Android
gradlew.bat :composeApp:assembleDebug
gradlew.bat :composeApp:assembleRelease          # R8 minified + shrinking

# Desktop
gradlew.bat :composeApp:run                      # or :composeApp:compileKotlinJvm for a compile check
gradlew.bat :composeApp:packagePortableRelease
gradlew.bat :composeApp:packageMsi               # needs the full JDK

# Compose compiler reports (opt-in) -> build/compose_reports
gradlew.bat :composeApp:compileDebugKotlin -PcomposeReports

# Mock bulb (UDP 38899), then run the app; it logs "Found bulbs | count=N"
go run tools/mock-wiz/main.go
```

---

## 12. Layout

```
composeApp/src/
├── commonMain/kotlin/com/rtapps/bulbous/
│   ├── App.kt                       # root composable, hazeSource, navigation, DialogHost
│   ├── di/                          # Koin module (single BulbRepository)
│   ├── model/                       # WizBulb, WizHome, Room, AppSettings, WizMessages, constants
│   ├── network/                     # UdpSocket/UdpSocketPool (expect), RateLimiter, WifiManager
│   ├── protocol/                    # BulbousProtocol, WizMessageCodec, core/
│   ├── repository/                  # BulbRepository + collaborators, BulbActionsFacade, core/
│   ├── ui/                          # components/, screens/ (+control/, manage/), shell/, theme/
│   ├── util/                        # AppLogger, HttpLogServer, haptics, error handling
│   └── viewmodel/                   # BulbViewModel, DiscoveryController, HomeRoomController
├── commonMain/composeResources/     # shared strings (values + values-es), drawables, fonts
├── commonTest/kotlin/com/rtapps/bulbous/    # protocol/, repository/, viewmodel/, util/ + fakes
├── jvmTest/kotlin/com/rtapps/bulbous/       # lint/ (ResourceLintTest), repository/ storage tests
├── androidMain/kotlin/com/rtapps/bulbous/   # app entry, controls/, tile/, widget/, actuals, res/
└── jvmMain/kotlin/com/rtapps/bulbous/       # main.kt, BulbousTray, actuals

baselineprofile/                     # startup-profile generator (needs a device/emulator)
tools/mock-wiz/main.go               # Go mock bulb: UDP 38899, registration/getPilot/setPilot
docs/                                # every reference document (index below)
```

---

## 13. Docs index

| File | Contents |
|---|---|
| [TODO.md](./TODO.md) | Active work tracker |
| [docs/GLOSSARY.md](./docs/GLOSSARY.md) | Domain vocabulary - use its terms, do not drift to synonyms |
| [docs/wiz-protocol.md](./docs/wiz-protocol.md) | Wire protocol: transport, methods, params, scenes, error codes |
| [docs/lessons.md](./docs/lessons.md) | Past regressions and the fixes that hold them |
| [docs/device-verify-checklist.md](./docs/device-verify-checklist.md) | On-device verification steps |
| [docs/adr/](./docs/adr/) | Architecture decisions (M3 Expressive, app-side Android-only Schedules) - flag, never silently contradict |
| [docs/research/](./docs/research/) | Research notes (Android 17 local-network behaviour, WiZ schedules/capabilities, publishing and legal). Source-material paths they cite under `.scratch/` were local scratch and were removed on 2026-11-23 - the notes stand on their own. |
| [docs/design/](./docs/design/) | Historical design references (pre-M3E) |
| [docs/redesign-brief.md](./docs/redesign-brief.md), [docs/stability-audit-2026-09-15.md](./docs/stability-audit-2026-09-15.md), [docs/archive/](./docs/archive/) | Historical briefs, audit, superseded specs |

Project skills live in `.agents/skills/` (gitignored, local): `unslop` for UI de-slop
reviews. Reinstall with `git clone --depth 1 https://github.com/heydamir/unslop` and copy
`skills/unslop` there.
