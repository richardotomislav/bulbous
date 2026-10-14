# System Architecture

## Overview

A local-only, cloud-free WiZ smart-bulb controller. Kotlin Multiplatform shares nearly all logic (protocol, repository, ViewModel, UI) between Android and Windows desktop; each platform contributes only thin actuals (sockets, storage, OS integrations).

## System Context

Single-user LAN application: the app runs on a phone or PC, talks directly to WiZ bulbs over UDP on the same Wi-Fi network. No servers, no accounts, no internet dependency for core control.

### Context Diagram

```
[ User ] --taps/sliders--> [ App (Android or Windows) ] --UDP:38899--> [ WiZ Bulb(s) ]
                                                          <--UDP:38900 (heartbeat)--
```

### Users

- **End user**: Controls one or more WiZ bulbs (on/off, brightness, color, temperature, scenes, groups) from a phone or desktop.

### External Systems

- **WiZ smart bulbs**: LAN peers speaking the reverse-engineered UDP+JSON protocol on port 38899/38900. No cloud API involved — "Allow local communication" must be enabled in the official WiZ app once, then this app talks directly.
- **`tools/mock-wiz/`**: A local Go-based bulb simulator used only for manual/dev testing, not a production dependency.

## Architecture Pattern

**Pattern**: Layered MVVM with a single shared repository, dependency-injected via Koin.
**Rationale**: One `commonMain` codebase must serve two very different platform shells (Android services/widgets, desktop tray/window) without duplicating state or polling logic. A single injected repository instance per process is the load-bearing constraint that keeps state consistent — the `architecture-detox` intent exists specifically because this constraint was violated (three independently-constructed repositories).

## Component Architecture

### Layer Map

```
ui/screens (Compose)
      |
      v
BulbViewModel  (androidx.lifecycle ViewModel, exposes StateFlow to Compose)
      |
      v
BulbRepository  (SINGLE instance per process, provided by Koin)
      |
      v
BulbousProtocol  (protocol/ + protocol/core/: discovery, setPilot/getPilot, scenes)
      |
      v
UdpSocketPool  (expect/actual: androidMain UdpSocketPool.android.kt, jvmMain UdpSocketPool.jvm.kt)
      |
      v
UdpSocket  (expect/actual raw java.net.DatagramSocket wrapper)
```

Persistence is a parallel branch off the repository, not a step in the control chain:

```
BulbRepository --uses--> BulbStoragePersistenceAdapter --uses--> BulbStorage (expect/actual)
                                                                    |-- androidMain: SharedPreferences
                                                                    '-- jvmMain: JSON file (FileBulbStorage)
```

### Components

| Component | Purpose | Dependencies |
|---|---|---|
| `ui/screens` + `ui/components` | Bulb list/control/onboarding/settings/manage screens, amber "Calm + Glow" tokens | `BulbViewModel`, `ui/theme/`, `Res.string.*` — presentation only, no direct repository/protocol access |
| `BulbViewModel` / `ThemeViewModel` | Bridge repository state to Compose `StateFlow`/`State` | `BulbRepository` (required constructor param, Koin factory — no fallback-constructing default) |
| `BulbRepository` (+ `repository/core/*`) | Single source of truth for bulb state; owns discovery polling loop + persistence collector; toggle/brightness/color/scene with optimistic update+rollback, group fanout | `BulbousProtocol`, `BulbStoragePersistenceAdapter` — Koin single, exactly ONE instance per process. Target ~500 lines via extracted collaborators (`HomeAutoSwitcher`, `GroupCommandFanout`, `withOptimisticUpdate`); audit flagged it at 1102 lines |
| `BulbousProtocol` (+ `protocol/core/*`) | Encode/decode WiZ UDP+JSON (`setPilot`, `getPilot`, `registration`, `pulse`, scenes), discovery broadcast | `UdpSocketPool`. Retry 3-5x/200-500ms; multi-NIC broadcast on Windows |
| `UdpSocketPool` / `UdpSocket` (expect/actual) | Raw socket lifecycle per platform | `java.net.DatagramSocket` (Android + JVM actuals); enforces `Dispatchers.IO` |
| `BulbStorage` / `BulbStoragePersistenceAdapter` (expect/actual) | Persist bulb list (IP, MAC, alias, last state) | Android: `SharedPreferences`; JVM: JSON file (`FileBulbStorage`). Never rename persisted keys casually |
| Android extras: TileService, ControlsService, Glance widget | OS-level toggle surfaces (Quick Settings, Device Controls, widget) | **MUST resolve `BulbRepository` via Koin** (`KoinComponent`/`inject()`), never construct their own — top audit finding, now a hard rule. Await `awaitInitialization()` first |
| `jvmMain/Main.kt` | Desktop bootstrap — tray + optional window | Calls `startKoin` before UI; resolves shared `BulbRepository` from Koin, no local construction |

## Data Flow

User action flows down through ViewModel to Repository, which optimistically updates its `StateFlow` (UI reacts immediately), then issues the UDP command; on failure it rolls back. Independently, the discovery loop and port-38900 heartbeat listener refresh state from the network, and persistence writes happen on every confirmed change.

```
UI event -> BulbViewModel -> BulbRepository.toggleBulb()
   |-- optimistic StateFlow update -> BulbousProtocol.setPilot() -> UdpSocketPool -> UDP:38899 -> bulb
   |-- on failure: rollback StateFlow
   '-- on success: BulbStoragePersistenceAdapter.save()

(background) bulb syncPilot broadcast -> UDP:38900 listener -> BulbRepository merges into StateFlow
```

## Technology Stack

| Layer | Technology | Purpose |
|-------|------------|---------|
| UI | Compose Multiplatform + Material3 | Shared screens across Android/desktop |
| State | Kotlin `StateFlow` + `androidx.lifecycle` ViewModel | Reactive UI state |
| DI | Koin | Single-instance repository/protocol/storage wiring |
| Protocol | Raw UDP sockets (`java.net.DatagramSocket` via expect/actual) | WiZ LAN control, no ktor/HTTP |
| Serialization | `kotlinx-serialization-json` | UDP JSON payloads + storage format |
| Persistence | SharedPreferences (Android) / JSON file (JVM) | Bulb list durability across restarts |
| Android extras | TileService, ControlsService, Glance | OS-level quick control surfaces |
| Desktop extras | Compose Desktop `Tray`/`Window` | System tray + optional window |

## Non-Functional Requirements

### Performance

- **Command latency**: UDP round-trip resolves within 2-5s max wait before declaring a bulb unreachable.
- **Slider responsiveness**: brightness/color changes debounced ~100ms to avoid flooding bulbs.
- **Discovery**: time-boxed loop (~10s), not a fixed iteration count.

### Security

- No secrets in source control (see `constitution.md`). WiZ protocol is unauthenticated by design (LAN characteristic, not a bug). Any debug/diagnostic HTTP server (`HttpLogServer`) must be gated behind debug builds or an explicit opt-in — never unconditional in release.

### Scalability

Not distributed-scale — a handful to a few dozen bulbs per user. "Scalability" means clean N-bulb/group handling without O(n^2) fanout duplication, not server-side scale.

## Constraints

- No ktor, no HTTP client libraries — protocol is raw UDP only.
- Exactly one `BulbRepository` instance per process (Koin-enforced).
- Persisted storage keys/schema must remain backward-compatible across refactors — do not rename them during the Wiz->Bulbous class rename.
- All network I/O must run on `Dispatchers.IO`; never touch the main/UI thread (Android throws `NetworkOnMainThreadException`).
- Windows requires multi-NIC broadcast enumeration — do not regress to default-route-only broadcast.

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Dependency injection | Koin (decided 2026-07-05) | Multiplatform-native, no codegen, fixes the multi-repository-instance bug at its root |
| Repository cardinality | Exactly one instance per process | Eliminates duplicate polling loops/persistence collectors found in audit |
| Network transport | Raw UDP via expect/actual, no ktor | WiZ protocol is UDP-only; adding an HTTP client would add nothing |
| Persistence | Platform-native simple storage (SharedPreferences / JSON file) | Data volume (a few bulb records) doesn't justify a database |
| Design tokens | Centralized `ui/theme/` (amber "Calm + Glow", One UI 8.5-inspired) | Prevents hardcoded colors/shapes/spacing scattered across screens; see `docs/design/` for visual references |
| Testing entry point | `commonTest` + `jvmTest` via kotlin-test | Fast, dependency-free, matches desktop target directly; CI runs the same gate on every push (restored 2026-10-14) |

---
*Adapted from specs.md - fabriqa.ai FIRE Flow template*
