# Bulbous

A multi-bulb WiZ smart-light controller for **Android** and **Windows desktop**, built with
Kotlin Compose Multiplatform. Bulbs are driven over the local LAN with the reverse-engineered
WiZ UDP + JSON protocol (port 38899) - no cloud, no account, no authentication.

Homes (network locations, auto-switched by Wi-Fi) and Rooms (virtual bulbs that fan commands
out to their members), a Quick Settings tile, Device Controls, a Glance widget and a desktop
tray all share the same protocol, discovery and state layer.

## Docs

| File | Contents |
|---|---|
| [AGENTS.md](./AGENTS.md) | Architecture, protocol invariants, coding/testing standards, build commands |
| [TODO.md](./TODO.md) | Active work |
| [docs/](./docs) | Protocol reference, lessons, glossary, ADRs, research |

## Build and run

From WSL against the Windows toolchain (details in [AGENTS.md](./AGENTS.md#11-build-and-run-wsl-against-the-windows-toolchain)):

```bash
# validation gate
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat :composeApp:compileDebugKotlin :composeApp:processDebugResources :composeApp:jvmTest"

# Android APK
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat :composeApp:assembleDebug"

# desktop
cmd.exe /c "set JAVA_HOME=%USERPROFILE%\AppData\Local\Programs\Android Studio\jbr&& gradlew.bat :composeApp:run"
```

No bulbs at hand? `go run tools/mock-wiz/main.go` puts up fake bulbs on UDP 38899.
