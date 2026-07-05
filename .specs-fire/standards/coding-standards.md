# Coding Standards

## Overview

Kotlin Multiplatform conventions for `com.rtapps.bulbous` (package root). These rules exist because this codebase already accumulated debt from ad-hoc naming, hardcoded UI values, and silent cancellation swallowing — see `architecture-detox` intent. Follow them for all new and modified code.

## Package & Naming

- Root package: `com.rtapps.bulbous` — every new file lives under this, mirrored per source set (`commonMain`, `androidMain`, `jvmMain`).
- Class/object names use the **Bulbous** prefix for domain types (`BulbousProtocol`, `BulbousTileService`, `BulbousControlsService`), not the legacy `Wiz` prefix — the rename from `Wiz*` to `Bulbous*` is intentional and ongoing; do not reintroduce `Wiz*` names in new code.
- **Class names must match file names** exactly (one primary public class/object per file, e.g. `BulbRepository` lives in `BulbRepository.kt`).

### Naming Conventions

| Element | Convention | Example |
|---------|------------|---------|
| Classes/Objects | PascalCase | `BulbRepository`, `UdpSocketPool` |
| Functions/properties | camelCase | `toggleBulb()`, `isInitialized` |
| Constants | SCREAMING_SNAKE_CASE (top-level `const val`) | `const val WIZ_PORT = 38899` |
| Composables | PascalCase, noun/verb phrase | `BulbControlScreen`, `AmberSwitch` |

## File Organization

### Project Structure

```
composeApp/src/
├── commonMain/kotlin/com/rtapps/bulbous/
│   ├── di/                # Koin modules (AppModule.kt)
│   ├── model/              # Serializable data classes
│   ├── network/            # UdpSocket (expect), UdpSocketPool (expect), BaseUdpSocketPool
│   ├── protocol/            # BulbousProtocol + protocol/core/* (discovery, bulb control)
│   ├── repository/          # BulbRepository + repository/core/* (storage, persistence, state)
│   ├── viewmodel/           # BulbViewModel, ThemeViewModel
│   ├── ui/
│   │   ├── screens/        # One file per screen
│   │   ├── components/     # Shared composables (switches, sliders, dialogs)
│   │   └── theme/          # Theme.kt, Shapes.kt, Spacing.kt — token source of truth
│   └── util/                # AppLogger (expect), small shared helpers
├── androidMain/kotlin/com/rtapps/bulbous/
│   ├── network/, repository/core/, util/   # .android.kt actuals
│   ├── tile/                # BulbousTileService
│   ├── controls/            # BulbousControlsService
│   └── widget/               # Glance widget + actions
└── jvmMain/kotlin/com/rtapps/bulbous/
    ├── network/, repository/core/, util/   # .jvm.kt actuals
    └── Main.kt               # fun main(), Tray setup
```

### Platform File Naming

- expect declarations live in `commonMain` with no suffix (e.g. `UdpSocket.kt`, `AppLogger.kt`).
- actual implementations use platform suffixes: **`.android.kt`** in `androidMain`, **`.jvm.kt`** in `jvmMain` (e.g. `UdpSocket.android.kt`, `UdpSocket.jvm.kt`, `AppLogger.android.kt`, `AppLogger.jvm.kt`, `BulbStorage.android.kt`, `BulbStorage.jvm.kt`). Never mix platform logic into a common-suffixed file.

## UI Strings — No Hardcoding

- **Never hardcode user-visible strings in composables.** All UI text goes through Compose Resources: `Res.string.<key>`.
- Every string key must exist in **both** `composeResources/values/strings.xml` (default, English) and `composeResources/values-es/strings.xml` (Spanish) — the app ships with complete ES localization; a key added to one without the other is a bug, not a partial commit.
- Placeholders use standard string-resource formatting (`stringResource(Res.string.foo, arg)`), never manual string concatenation for user-facing text.

## Theming — No Hardcoded Visual Values

- **Never hardcode colors, shapes, or spacing dp values directly in a composable.** Pull from:
  - Colors: `MaterialTheme.colorScheme.*` or the amber "Calm + Glow" tokens defined in `ui/theme/Theme.kt`.
  - Shapes: `ui/theme/Shapes.kt` (squircle/rounded tokens for the One UI 8.5 look).
  - Spacing: `ui/theme/Spacing.kt` (no raw `.dp` literals scattered through screens).
- If a new visual constant is needed, add it to the appropriate theme file first, then reference it — don't inline a one-off value "just this once."

## Error Handling

**Approach**: `Result<T>` for operations that can fail (network calls, storage I/O, protocol parsing). Do not use unchecked exceptions to signal expected failure paths across layer boundaries (repository -> viewmodel -> UI).

**Guidelines**:
- Every `catch` block in a `suspend` function MUST check for and rethrow `CancellationException` before handling other exceptions — swallowing cancellation breaks structured concurrency and leaks coroutine scopes (this was an audit finding: repository/protocol scope leaks on shutdown).
- Wrap protocol/network operations in `Result<T>`, surface failures to the ViewModel as state, not as thrown exceptions the UI must catch.
- Optimistic UI updates (bulb toggle before network confirms) must have a rollback path on failure — this logic should live in one shared helper, not copy-pasted per call site.

**Example**:

```kotlin
suspend fun setPilot(ip: String, params: Map<String, Any>): Result<Unit> {
    return try {
        // ... send UDP command, await response ...
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppLogger.e("BulbousProtocol", "setPilot failed for $ip", e)
        Result.failure(e)
    }
}
```

## Logging

**Tool**: `AppLogger` (expect/actual, `util/AppLogger.kt` + `.android.kt`/`.jvm.kt`) — **never use `println` or raw `System.out`**. `AppLogger` routes to `android.util.Log` on Android and console/file on JVM consistently.

**Guidelines**:
- Always log: protocol send/receive failures, discovery timeouts, repository state-transition errors, uncaught exceptions in service callbacks (Tile/Controls/Widget).
- Never log: full UDP payloads at info level in release builds (debug-gate verbose payload dumps), any persisted storage content that could resemble user data dumps.
- No emojis in log messages (repo-wide rule).

## Dependency Injection Pattern

- Resolve `BulbRepository` and its dependencies via Koin (`KoinComponent` + `inject()`, or constructor injection where the call site is already Koin-managed) — never construct `BulbRepository(...)` directly outside the Koin module definition itself.
- Android services/receivers (TileService, ControlsService, Glance actions) and `jvmMain/Main.kt` must all resolve the same singleton instance, not build their own.

## Comments and Documentation

- Comment non-obvious protocol quirks (e.g. why a retry count or debounce interval is a specific value) — the WiZ UDP protocol has undocumented firmware-version-dependent behavior worth preserving as comments.
- Skip comments that restate the code; prefer clear naming over narration.
- No formal KDoc requirement, but public repository/protocol methods should have a one-line summary if the method name alone doesn't make behavior obvious (e.g. retry/timeout semantics).

## Anti-Patterns to Avoid

- **Multiple `BulbRepository` instances**: exactly one per process, via Koin. Constructing a second one (directly or via a ViewModel fallback default) duplicates polling loops and persistence collectors.
- **String-prefix type checks** (e.g. `mac.startsWith("group_")`): use a proper sealed type / `isGroup` field instead of string sniffing.
- **Copy-pasted fanout/optimistic-update logic**: extract shared collaborators (e.g. `GroupCommandFanout`, `withOptimisticUpdate`) rather than duplicating across TileService/ControlsService/Widget/screens.
- **God classes**: keep files near single-responsibility size; when a file balloons (repository/viewmodel/screen files have historically hit 800-1600 lines), decompose into `core/` collaborators rather than continuing to grow one file.
- **Global static singletons** (e.g. `Application.instance.repository`): replaced by Koin injection — do not reintroduce this pattern.

---
*Adapted from specs.md - fabriqa.ai FIRE Flow template*
