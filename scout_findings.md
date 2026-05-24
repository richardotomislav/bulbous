# Scout Findings - WiZ Bulb Controller (Bulbous)

## Project Overview
- **Name**: Bulbous (WiZ Bulb Controller)
- **Type**: Kotlin Compose Multiplatform (KMP) application
- **Targets**: Android (API 26+) and Windows Desktop (JVM)
- **Purpose**: Multi-bulb WiZ smart-light controller using local LAN UDP protocol
- **Project Structure**: Standard KMP layout with `composeApp/src/{commonMain,androidMain,jvmMain}`

---

## 1. Project Structure & Module Layout

### Directory Structure
```
composeApp/src/
├── commonMain/kotlin/com/rtapps/bulbous/
│   ├── model/              # Data models (WizBulb, AppSettings, BulbGroup, etc.)
│   ├── network/            # UdpSocket (expect), UdpSocketPool, RateLimiter, WifiManager
│   ├── protocol/           # BulbousProtocol, core interfaces (WizBulbControl, WizDiscovery)
│   ├── repository/         # BulbRepository, BulbStorage (expect), BulbPersistence
│   ├── repository/core/    # BulbStateManager, BulbStoragePersistenceAdapter
│   ├── ui/                 # Composable screens and components
│   │   ├── components/     # BulbCard, ColorWheel, RenameDialog
│   │   └── screens/        # BulbControlScreen, BulbListScreen, ManageBulbsScreen, OnboardingScreen, ScanningScreen, SettingsScreen
│   ├── util/               # AppLogger, CommonErrorHandler, HttpLogServer, Platform, TimeUtils
│   ├── viewmodel/          # BulbViewModel, ThemeViewModel
│   └── App.kt              # Root composable with navigation
├── androidMain/kotlin/com/rtapps/bulbous/
│   ├── BulbousApplication.kt
│   ├── MainActivity.kt
│   ├── controls/           # BulbousControlsService (Device Controls API 30+)
│   ├── network/            # UdpSocket.android.kt, UdpSocketPool.android.kt, WifiManager.android.kt
│   ├── repository/core/    # BulbStorage.android.kt (SharedPreferences)
│   ├── tile/               # BulbousTileService (Quick Settings API 24+), TileUtils
│   ├── util/               # AppBackHandler, AppLogger, HapticFeedback, HttpLogServer, Platform, TimeUtils
│   └── widget/             # BulbousWidget, BulbousWidgetReceiver, RefreshAction, ToggleBulbAction, WidgetUpdater
├── jvmMain/kotlin/com/rtapps/bulbous/
│   ├── main.kt             # Desktop entry point
│   ├── BulbousTray.kt      # System tray integration
│   ├── network/            # UdpSocket.jvm.kt, UdpSocketPool.jvm.kt, WifiManager.jvm.kt
│   └── repository/core/    # BulbStorage.jvm.kt, FileBulbStorage.kt
└── composeResources/       # Shared resources (strings, icons)
```

### Key Observations
- Uses **package name**: `com.rtapps.bulbous`
- **No iOS or Web targets** - focused on Android + Desktop JVM
- **No test source directories** (commonTest, androidTest, jvmTest) - tests only in build artifacts
- **Resources**: Uses Compose resource system with generated resources
- **Gradle**: Version catalog in `gradle/libs.versions.toml`

---

## 2. Build Configuration

### Root Configuration
- **settings.gradle.kts**: Enables `TYPESAFE_PROJECT_ACCESSORS`, includes `:composeApp`
- **Root build.gradle.kts**: Plugin management with version catalog references

### ComposeApp Module (build.gradle.kts)
- **Plugins**: kotlinMultiplatform, androidApplication, composeMultiplatform, composeCompiler, kotlinSerialization
- **Kotlin**: 2.3.21
- **Compose Multiplatform**: 1.10.3
- **Android**: compileSdk=36, minSdk=26, targetSdk=36
- **Dependencies**:
  - Compose: runtime, foundation, material3, ui, components-resources, uiToolingPreview, materialIconsExtended
  - AndroidX: activity-compose, lifecycle-viewmodel-compose, lifecycle-runtime-compose
  - KotlinX: coroutines-core, serialization-json, datetime
  - Glance: glance-appwidget, glance-material3 (for Android widgets)
  - Desktop: compose.desktop.currentOs
- **Desktop packaging**: MSI, DMG, DEB via `compose.desktop` block
- **Custom tasks**: `packagePortable`, `packagePortableRelease` for ZIP distributions

### Version Catalog (gradle/libs.versions.toml)
- **AGP**: 8.9.1
- **Kotlin**: 2.3.21
- **Compose Multiplatform**: 1.10.3
- **Coroutines**: 1.10.2
- **Serialization**: 1.11.0
- **Material3**: 1.10.0-alpha05
- **Glance**: 1.1.1

---

## 3. Existing Code Patterns & Architecture

### Architecture Layers
1. **Model Layer** (`model/`): Serializable data classes (WizBulb, WizRequest, WizResponse, AppSettings, BulbGroup, WizHome, etc.)
2. **Network Layer** (`network/`): UdpSocket (expect/actual), UdpSocketPool, RateLimiter, WifiManager
3. **Protocol Layer** (`protocol/`): BulbousProtocol implements WizBulbControl, WizDiscovery, BulbousProtocolCore
4. **Repository Layer** (`repository/`): BulbRepository (StateFlow-based), BulbStorage (expect), BulbPersistence
5. **ViewModel Layer** (`viewmodel/`): BulbViewModel (Android ViewModel), ThemeViewModel
6. **UI Layer** (`ui/`): Composable functions with Material3 styling

### Design Patterns
- **expect/actual**: Platform-specific implementations (UdpSocket, BulbStorage, WifiManager, etc.)
- **Repository Pattern**: BulbRepository manages state and persistence
- **StateFlow**: Reactive state management throughout (bulbs, settings, discovery logs, etc.)
- **Coroutine-based**: All network I/O on Dispatchers.IO
- **Pool Pattern**: UdpSocketPool for socket reuse
- **Rate Limiting**: RateLimiter class prevents UDP flooding
- **Dependency Injection**: Manual DI via constructor injection
- **Singleton Pattern**: BulbousApplication holds shared repository instance for Android services

### Error Handling
- **WizError** sealed class hierarchy (NetworkError, ProtocolError, BulbError, DiscoveryError, UnknownError)
- **CommonErrorHandler** utility for consistent error creation
- **Result<T>** pattern used throughout for operations

---

## 4. Platform-Specific Implementations

### Android (androidMain)
- **UdpSocket.android.kt**: Uses java.net.DatagramSocket, broadcast to 255.255.255.255
- **BulbStorage.android.kt**: SharedPreferences-based persistence
- **WifiManager.android.kt**: Android ConnectivityManager wrapper
- **BulbousApplication.kt**: Custom Application class with shared repository
- **Services**:
  - `BulbousTileService`: Quick Settings tile (API 24+)
  - `BulbousControlsService`: Device Controls (API 30+)
  - `BulbousWidgetReceiver`: AppWidgetProvider for home screen widgets
- **Widget**: Glance-based BulbousWidget with ToggleBulbAction

### Desktop/JVM (jvmMain)
- **UdpSocket.jvm.kt**: Multi-NIC broadcast using NetworkInterface.getNetworkInterfaces()
- **BulbStorage.jvm.kt**: Delegates to FileBulbStorage
- **FileBulbStorage.kt**: File-based JSON persistence
- **WifiManager.jvm.kt**: No-op implementation (returns null for BSSID/SSID)
- **main.kt**: Application entry point with Tray integration
- **BulbousTray.kt**: System tray with per-bulb toggle menu items

### Shared (commonMain)
- All business logic, protocol handling, state management, and UI components
- Uses `expect` declarations for platform-specific features

---

## 5. UDP Socket Implementation

### Common Interface (UdpSocket.kt)
```kotlin
expect class UdpSocket() {
    suspend fun send(address: String, port: Int, data: ByteArray): Result<Unit>
    suspend fun broadcast(port: Int, data: ByteArray): Result<Unit>
    suspend fun receive(timeoutMs: Long): Result<UdpPacket?>
    fun close()
    fun isClosed(): Boolean
    fun setTimeout(timeoutMs: Int): Result<Unit>
}
```

### Android Implementation
- Uses standard java.net.DatagramSocket
- `broadcast()` sends to 255.255.255.255 (single NIC assumption)
- All operations wrapped in `withContext(Dispatchers.IO)`

### Desktop/JVM Implementation
- **Critical Feature**: Multi-NIC broadcast support
- Enumerates all `NetworkInterface` instances
- Collects broadcast addresses from each interface
- Sends broadcast on each subnet's broadcast address
- Also includes 255.255.255.255 as fallback
- Handles failures on individual interfaces gracefully

### Socket Pool (UdpSocketPool)
- **BaseUdpSocketPool**: Abstract base with pool management
- Thread-safe using ConcurrentLinkedQueue and Mutex
- Tracks statistics (created, reused, pool size)
- Platform-specific implementations extend base class
- Prevents socket exhaustion with reuse pattern

---

## 6. WiZ Protocol Handling

### Protocol Constants (WizConstants.kt)
- **Command Port**: 38899
- **Heartbeat Port**: 38900
- **UDP Buffer Size**: 8192 bytes
- **Retry Configuration**: MAX_RETRIES=5, RETRY_DELAY_MS=200, BACKOFF_MULTIPLIER=1.5, MAX_RETRY_DELAY_MS=2000
- **Timeout Configuration**: COMMAND_TIMEOUT_MS=5000, SCAN_TIMEOUT_MS=1000, DISCOVERY_TIMEOUT_MS=500, DISCOVERY_TOTAL_TIMEOUT_MS=10000
- **Slider Throttle**: SLIDER_THROTTLE_MS=100, GLOBAL_THROTTLE_MS=150
- **Rate Limit**: DEFAULT_RATE_LIMIT=5 requests per 1000ms per IP

### BulbousProtocol (Main Implementation)
- Implements WizBulbControl, WizDiscovery, BulbousProtocolCore
- **Key Features**:
  - Request ID tracking to prevent UDP cross-talk
  - Rate limiting via RateLimiter
  - Socket pooling via UdpSocketPool
  - Retry logic with exponential backoff
  - ID validation in responses
  - Broadcast discovery with getPilot and registration methods
  - Subnet scanning (scanSubnet) with progress reporting
  - Heartbeat registration/unregistration

### Discovery Methods
- `discover()`: Broadcast discovery, returns List<WizBulb>
- `discoverByMac(mac)`: Targeted discovery for specific MAC
- `scanSubnet(subnet)`: Deep scan of local subnet (1-254), with progress callback
- `refreshBulb(ip, mac)`: Get fresh state from bulb

### Control Methods
- `sendCommand(ip, method, params)`: Core command dispatch with retries
- `sendCommandSingleShot()`: Fire-and-forget variant
- Convenience methods: turnOn, turnOff, setBrightness, setTemperature, setColor, setScene, pulse, reboot, reset

### Response Parsing
- Parses JSON responses into WizBulb objects
- Handles getPilot, getSystemConfig, and other method responses
- Extracts: state, dimming, sceneId, temp, r/g/b, rssi, speed, cctRange, moduleName
- Determines capabilities (hasRgb, hasTemp) from response data

---

## 7. State Management Patterns

### BulbRepository
- **Primary state source**: Maintains List<WizBulb> as StateFlow
- **Features**:
  - Virtual bulb groups (prefixed with "group_")
  - Home-based filtering
  - Online/offline tracking
  - Optimistic updates with rollback on failure
  - Post-control refresh scheduling
  - Automatic persistence via debounced save
  - Wi-Fi home detection loop (auto-switches home based on BSSID/SSID)

### StateFlow Usage
- `_bulbs`: MutableStateFlow<List<WizBulb>> - core bulb list
- `_settings`: MutableStateFlow<AppSettings> - app settings
- `_isScanning`: MutableStateFlow<Boolean> - discovery state
- `_discoveryLogs`: MutableStateFlow<List<String>> - discovery progress
- `_currentScanningIp`: MutableStateFlow<String?> - current scan target

### ViewModel Integration
- **BulbViewModel**: Android ViewModel with viewModelScope
- **Reactive**: Combines repository flows for derived state
- **Throttling**: Debounced flows for slider updates (100ms)
- **Error Handling**: _lastError StateFlow for UI feedback
- **Navigation State**: Manages screen navigation
- **Periodic Refresh**: Auto-refreshes bulb states every 30 seconds (when in foreground)

---

## 8. UI Patterns (Compose)

### Navigation
- **App.kt**: Root composable with AnimatedContent-based navigation
- **Screens**: OnboardingScreen, ScanningScreen, BulbListScreen, BulbControlScreen, ManageBulbsScreen, SettingsScreen
- **State-driven**: Navigation based on viewModel state (selectedBulb, showSettings, etc.)
- **Animations**: Custom transition specs for different navigation paths

### Components
- **BulbCard**: Individual bulb control card with toggle, brightness slider, color controls
- **ColorWheel**: Custom color picker component
- **RenameDialog**: Modal dialog for bulb renaming

### Theme
- **BulbousTheme**: Custom Material3 theme with dark/light support
- **Dynamic**: Follows system theme or user preference
- **Resources**: Uses Compose resource system for strings and icons

### Desktop-Specific
- **Tray Integration**: BulbousTray composable with per-bulb menu items
- **Window Management**: Minimize-to-tray behavior
- **HiDPI Support**: OPENGL rendering mode, uiScale enabled

### Android-Specific
- **Edge-to-edge**: Enabled in MainActivity
- **Back Handling**: Custom back press handling
- **Services Integration**: Quick Settings, Device Controls, Widgets

---

## 9. Persistence

### Storage Interface (BulbStorage)
```kotlin
expect class BulbStorage {
    suspend fun loadBulbs(): List<WizBulb>
    suspend fun saveBulbs(bulbs: List<WizBulb>)
    suspend fun clearBulbs()
    suspend fun loadSettings(): AppSettings
    suspend fun saveSettings(settings: AppSettings)
}
```

### Android Implementation
- **SharedPreferences**: Stores bulbs and settings as JSON strings
- **Keys**: `stored_bulbs_json`, `app_settings_json`
- **Serialization**: Kotlinx Serialization JSON
- **Requires**: Context set via `setContext()` before use

### Desktop Implementation
- **FileBulbStorage**: JSON files in user home directory
- **Location**: `~/WiZController/` (or equivalent on Windows)
- **Files**: `bulbs.json`, `settings.json`
- **BulbStorage.jvm**: Delegates to FileBulbStorage

### BulbStoragePersistenceAdapter
- Wraps BulbStorage with additional persistence logic
- Provides BulbPersistence interface implementation

---

## 10. Additional Features

### Rate Limiting
- **RateLimiter** class with token bucket algorithm
- Configurable limits per IP address
- Default: 5 requests per 1000ms per IP
- Used in BulbousProtocol to prevent UDP flooding

### Logging
- **AppLogger**: Unified logging with tag-based filtering
- **File Logging**: Optional (disabled by default on desktop)
- **Log Export**: ViewModel supports exporting logs to file

### HTTP Log Server
- **HttpLogServer**: Local HTTP server on port 8080
- Serves log files for debugging
- Started on desktop app launch

### Multi-Bulb Support
- **Bulb Groups**: Virtual groups that act as single entities
- **Group Operations**: Parallel command execution on all members
- **Home Management**: Multiple homes with auto-switching based on Wi-Fi

### Onboarding Flow
- **OnboardingScreen**: Welcome screen with "Start Discovery" button
- **ScanningScreen**: Real-time discovery with IP progress and logs
- **First-boot Detection**: Uses AppSettings.isOnboardingCompleted

### Scene Support
- **35+ Scenes**: Full scene ID table support
- **Scene 40**: Dim-to-warm scene support

---

## 11. Tests

### Current State
- **No test source files** in the project (no commonTest, androidTest, jvmTest directories)
- **Build artifacts** show previous test classes existed (WizBulbTest, WizConstantsTest, WizMessagesTest, RateLimiterTest)
- **Test infrastructure**: Likely removed or not committed

### Test Coverage Gaps
- No unit tests for protocol layer
- No unit tests for repository
- No UI tests
- No integration tests
- RateLimiter had comprehensive tests (visible in build artifacts)

---

## 12. Recent Changes & Issues (from TODO.md)

### Recently Completed
- Fixed Android Native Layer and Communication
- Implemented new Android icons
- Added all 35 WiZ scenes + scene 40 (Dim to Warm)
- Refactored sliders with haptics (EFFECT_TICK on API 29+)
- Added bulb grouping with virtual groups
- Fixed UDP cross-talk with ID validation
- Fixed coroutine leaks with proper close() propagation
- Optimized discovery (10s time-based loop vs 500-iteration wait)
- Fixed thread pool exhaustion with Semaphore(32) in scanSubnet
- Fixed UI freezes by removing global mutex from long-running operations
- Fixed Android Controls hang (missing subscriber.onComplete())
- Implemented multi-screen discovery onboarding
- Fixed Group Creation LazyColumn crash (duplicate keys)
- Added HiDPI support (OPENGL, uiScale)

### Known Issues
- None listed in TODO.md

---

## 13. Clarification Questions

1. **Test Strategy**: The project has no test source files but has test build artifacts. Should tests be re-introduced? If so, what's the preferred testing approach (unit tests, integration tests, UI tests)?

2. **Mesh Network Support**: TODO.md mentions "Remove mesh network support" was completed. There are still references to MeshNetworkManager in AGENTS.md. Is mesh network code fully removed or just disabled?

3. **Build Stability**: The project has had "Fix CRITICAL network bugs" and "Fix compilation warnings" tasks. Are there any known compilation issues or runtime crashes that need attention?

4. **Platform Parity**: Android has Quick Settings, Device Controls, and Widgets. Desktop has Tray integration. Are there any desktop-specific features that need parity with Android (e.g., notifications, background discovery)?

5. **Localization**: TODO.md mentions hardcoded strings need migration to strings.xml. What's the current state of localization support and is this a priority?

---

## 14. Files Retrieved

1. `build.gradle.kts` (root) - Project plugin management
2. `settings.gradle.kts` - Project structure and dependencies
3. `composeApp/build.gradle.kts` - Module build configuration
4. `gradle/libs.versions.toml` - Version catalog
5. `TODO.md` - Active task tracker
6. `AGENTS.md` - Project documentation
7. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/network/UdpSocket.kt` - UDP socket interface
8. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/network/UdpSocket.android.kt` - Android UDP implementation
9. `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/network/UdpSocket.jvm.kt` - Desktop UDP implementation
10. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/protocol/BulbousProtocol.kt` - WiZ protocol implementation
11. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` - State management
12. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/BulbousBulb.kt` - Data model
13. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt` - Root composable
14. `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` - Desktop entry point
15. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/MainActivity.kt` - Android entry point
16. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` - ViewModel
17. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/network/BaseUdpSocketPool.kt` - Socket pool base
18. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/tile/BulbousTileService.kt` - Quick Settings
19. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/controls/BulbousControlsService.kt` - Device Controls
20. `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/BulbousTray.kt` - System tray
21. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/repository/core/BulbStorage.android.kt` - Android storage
22. `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/repository/core/BulbStorage.jvm.kt` - Desktop storage
23. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/core/BulbStorage.kt` - Storage interface

---

## 15. Start Here

**File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/protocol/BulbousProtocol.kt`

**Reason**: This is the core protocol implementation that handles all WiZ bulb communication. Understanding this file provides insight into:
- How commands are sent and responses received
- The retry and backoff logic
- Discovery mechanisms
- ID-based response matching (critical for preventing cross-talk)
- The socket pooling integration

This file connects to the network layer (UdpSocket), the model layer (WizBulb), and is used by the repository layer. It's the central piece of the application's functionality.
