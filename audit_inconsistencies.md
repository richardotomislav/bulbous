# WiZ Bulb Controller Codebase Audit - Inconsistency Findings

**Role:** Inconsistency Checker  
**Goal:** Identify naming, style, or architectural inconsistencies.

---

## 1. Naming Conventions

### 1.1 Expect/Actual File Suffixes
There is an inconsistent use of platform suffixes for platform-specific implementations.
*   **Suffix used (.android.kt / .jvm.kt):** `Platform`, `HttpLogServer`, `UdpSocket`, `UdpSocketPool`.
*   **Suffix NOT used:** `AppLogger`, `BulbStorage`, `HapticFeedback`.
*   **Recommendation:** Standardize on one approach. Kotlin Multiplatform best practice is either to keep names identical across source sets or consistently use suffixes if preferred for IDE clarity.

### 1.2 Resource Naming
*   `composeResources/values/strings.xml` uses `snake_case` for keys (standard for Android/Compose), but some new keys are being added inconsistently or hardcoded in UI.

---

## 2. Architectural Inconsistencies

### 2.1 Package Organization
*   Several core classes are located in the root package (`com.example.wiztroller`) instead of organized sub-packages:
    *   `AppLogger.kt`, `BulbStorage.kt`, `HapticFeedback.kt`, `HttpLogServer.kt`, `Platform.kt`.
*   **Recommendation:** Move these to `com.example.wiztroller.core` or `com.example.wiztroller.util`.

### 2.2 Redundant Constants
*   `MeshNetworkManager` defines its own constants (`AUTO_MESH_GROUP`, `MAX_BULBS_PER_GROUP`) which are also defined in `WizConstants`.
*   **Recommendation:** Consolidate all global constants into `WizConstants`.

### 2.3 Error State Redundancy
*   `BulbViewModel` maintains two separate error states:
    *   `_error: MutableStateFlow<String?>`
    *   `_lastError: MutableStateFlow<WizError?>`
*   `BulbListScreen` primarily uses `error`, while most `BulbViewModel` methods update `_lastError`. This leads to missed error updates in the UI.
*   **Recommendation:** Standardize on `_lastError` (using the `WizError` sealed class) and update the UI to consume it.

---

## 3. Style & Pattern Deviations

### 3.1 Hardcoded Strings (Localization)
Despite having a `strings.xml` file, many strings are hardcoded in English:
*   **UI:** `BulbCard.kt` hardcodes "Rename" in the dropdown menu.
*   **Logic:** `WizConstants` contains many hardcoded error messages (e.g., `ERROR_RATE_LIMIT_EXCEEDED = "Rate limit exceeded"`).
*   **Exceptions:** `BulbRepository` and `BulbViewModel` create `WizError` instances with hardcoded string messages.
*   **Recommendation:** Move all user-facing strings and error messages to `strings.xml`.

### 3.2 Haptic Feedback Implementation
Mixed approaches for haptic feedback:
*   **Manual:** `IconButton(onClick = { haptic.clickFeedback(); ... })`
*   **Automated:** Using `MutableInteractionSource` and `LaunchedEffect` to listen for presses (e.g., in `BulbCard` and `GlobalControlsCard`).
*   **Recommendation:** Standardize on one approach to ensure consistent tactile feel across the app.

### 3.3 Documentation vs. Implementation
*   `BulbViewModel` KDoc states that slider changes are throttled to **~100ms**.
*   The actual implementation uses `WizConstants.SLIDER_THROTTLE_MS`, which is set to **40ms**.
*   **Recommendation:** Update KDoc or constant to match intended behavior.

---

## 4. UI/UX Inconsistencies

### 4.1 Signal Strength Visualization
*   `getSignalIcon` in `BulbCard.kt` returns the same `Icons.Filled.Wifi` icon for `EXCELLENT`, `GOOD`, and `FAIR` strengths. Only `WEAK` shows a different icon (`WifiOff`).
*   **Recommendation:** Use different icons (e.g., `Wifi_1_bar`, `Wifi_2_bar`) to provide better visual feedback.

### 4.2 Unused Code
*   `BulbCard.kt` imports `twoStepToggle` from `com.example.wiztroller.HapticFeedback`, but it is never used in the file.

---

## 5. Coroutine & State Management

### 5.1 Repository Scoping
*   `BulbRepository` creates `CoroutineScope(Dispatchers.IO)` inside methods (e.g., `refreshAllBulbs`, `update`). This bypasses structured concurrency as these scopes are not tied to any lifecycle and cannot be easily cancelled by the caller.
*   **Recommendation:** Inject a `CoroutineScope` or use the caller's scope where possible.

### 5.2 Mesh Network Integration
*   `MeshNetworkManager` is instantiated inside `BulbRepository` with a fragile cast: `protocolCore as? WizProtocol ?: WizProtocol()`.
*   The Mesh logic is currently secondary and not fully surfaced in the main UI list, creating a "hidden" architectural layer.

---
*End of Audit Report*
