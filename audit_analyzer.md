# WiZ Bulb Controller - Codebase Audit

## 1. Module Structure

The project follows a Kotlin Multiplatform (KMP) structure with Compose Multiplatform for the UI.

- **`commonMain`**: The core of the application.
  - **`model/`**: Data classes for bulbs (`WizBulb`), requests, responses, and constants.
  - **`protocol/`**: WiZ UDP protocol implementation (`WizProtocol`) and core interfaces.
  - **`repository/`**: State management and orchestration (`BulbRepository`).
  - **`viewmodel/`**: ViewModels for UI state (`BulbViewModel`, `ThemeViewModel`).
  - **`network/`**: Networking abstractions (`UdpSocket`, `UdpSocketPool`, `RateLimiter`).
  - **`ui/`**: Shared Compose UI components and screens.
  - **`util/`**: Logging and error handling utilities.
- **`androidMain`**: Android-specific integrations.
  - **Services**: `WizTileService` (Quick Settings), `WizControlsService` (Device Controls).
  - **Widget**: `WizWidget` using Jetpack Glance.
  - **Platform**: Android-specific `UdpSocket` and `BulbStorage`.
- **`jvmMain`**: Desktop-specific (Windows/Linux/macOS) integrations.
  - **Entry Point**: `main.kt` and `WizTray` for system tray integration.
  - **Platform**: JVM-specific `UdpSocket` (multi-NIC support) and `FileBulbStorage`.

## 2. Key Classes & Responsibilities

| Class | Responsibility |
|-------|----------------|
| `WizProtocol` | Implements the low-level WiZ UDP protocol. Handles command formatting (JSON), retries, timeouts, and discovery. |
| `BulbRepository` | Acts as the single source of truth for bulb states. Coordinates discovery, persistence, and protocol operations. Manages mesh networks. |
| `BulbViewModel` | Exposes repository state to the UI. Handles user interactions and implements throttling/debouncing for slider-based controls to prevent flooding bulbs. |
| `UdpSocket` | (Expect/Actual) Platform-specific UDP implementation. JVM version handles multi-NIC broadcasting for Windows. |
| `MeshNetworkManager` | Manages bulb grouping and group-wide commands. |
| `UdpSocketPool` | Manages a pool of UDP sockets to optimize resource usage and handle concurrent operations. |
| `RateLimiter` | Prevents flooding specific bulbs with too many requests in a short window. |

## 3. Data Flow: Bulb Toggle Operation

The following steps trace a toggle action from the UI to the hardware and back:

1.  **User Action**: User clicks the toggle switch on a `BulbCard` in the `BulbListScreen`.
2.  **UI -> ViewModel**: `BulbCard` calls `viewModel.toggle(mac)`.
3.  **ViewModel -> Repository**: `BulbViewModel` launches a coroutine and calls `repository.toggleBulb(mac)`.
4.  **Repository -> Protocol**:
    - `BulbRepository` retrieves the current state of the bulb from its internal `StateFlow`.
    - It calls `bulbControl.turnOn()` or `bulbControl.turnOff()` via the protocol interface.
5.  **Protocol -> Networking**:
    - `WizProtocol` constructs a JSON request (e.g., `{"method":"setPilot","params":{"state":true}}`).
    - It acquires a socket from `UdpSocketPool`.
    - It checks the `RateLimiter` for the target IP.
    - It calls `socket.send(ip, 38899, payload)`.
6.  **Networking -> Hardware**: `UdpSocket` (platform-specific) sends the UDP datagram to the bulb.
7.  **Hardware -> Networking**: The WiZ bulb processes the command and sends back a UDP response (e.g., `{"result":{"success":true}}`).
8.  **Networking -> Protocol**: `UdpSocket.receive()` captures the response.
9.  **Protocol -> Repository**: `WizProtocol` parses the JSON and returns a `Result<Boolean>` to the repository.
10. **Repository State Update**: If successful, `BulbRepository` updates the specific bulb in its `_bulbs` `StateFlow` using `updateBulb()`.
11. **Repository -> Persistence**: The `BulbRepository` `init` block observes bulb updates and saves them to persistent storage (debounced).
12. **State -> UI**: The updated `bulbs` `StateFlow` in the `BulbViewModel` triggers a recomposition of the Compose UI, reflecting the new state.

## 4. Networking Stack

- **Protocol**: WiZ local UDP protocol (Port 38899 for commands, 38900 for heartbeats).
- **Transport**: JSON over UDP.
- **Resilience**:
  - **Retries**: `WizProtocol` implements exponential backoff retries (defined in `WizConstants`).
  - **Timeouts**: Configurable timeouts for commands, discovery, and subnet scans.
  - **Rate Limiting**: Per-IP rate limiting to protect bulb firmware from crashing under high load.
- **Platform-Specific Implementation**:
  - **Android**: Uses `java.net.DatagramSocket`. Broadcasts to `255.255.255.255`.
  - **Desktop (JVM)**: Uses `java.net.DatagramSocket`. Crucially, it enumerates all active `NetworkInterface`s and sends discovery broadcasts to each subnet's broadcast address. This solves the "Windows discovery failure" where `255.255.255.255` only routes to the primary interface.

## 5. Architectural Patterns

- **Clean Architecture**: Separation of concerns between protocol (data source), repository (domain/data orchestration), and UI (presentation).
- **MVVM**: Use of ViewModels and `StateFlow` for reactive UI updates.
- **Dependency Injection**: Manual DI through constructor injection (e.g., `BulbRepository` takes protocol and persistence interfaces).
- **Strategy Pattern**: `UdpSocket` uses the `expect/actual` pattern to provide platform-optimal networking implementations.
- **Adapter Pattern**: `BulbStoragePersistenceAdapter` adapts the basic `BulbStorage` interface to the more comprehensive `BulbPersistence` used by the repository.
