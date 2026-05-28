# Research: Windows Desktop Compilation Factors for WiZ Bulb Controller

## Summary
Kotlin Compose Multiplatform Desktop 1.11.0 (May 2026) fully supports Windows 10/11 on x86-64 and arm64, with native packaging via the Compose Gradle plugin and `jpackage`. The Tray API works but has Windows-specific limitations (CJK fonts, HiDPI, notification requirements). UDP broadcast on Windows requires explicit multi-NIC handling since `255.255.255.255` only sends on the default route. The WiZ UDP protocol remains stable, but firmware updates introduce new features and edge cases. jpackage on JDK 21 has active issues with MSI signing and WiX Toolset compatibility that affect Windows packaging pipelines.

**Critical for Windows compilation:** JDK 21's jpackage has open bugs with MSI code signing (JDK-8326447) and requires WiX Toolset v3 (no longer maintained), not v4. Compose 1.11.0 + Gradle build cache/composite builds can cut CI times by 65-73%.

---

## Findings

### 1. Kotlin Compose Multiplatform Desktop (JVM)

1. **Latest Stable**: Compose Multiplatform **1.11.0** released May 13, 2026, with Windows 10 support for x86-64 and arm64 architectures. [Release 1.11.0](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.11.0)

2. **Windows Support**: Officially supports Windows 10/11 desktop targets. Compose Multiplatform targets JVM and provides high-performance hardware-accelerated UI. [Compatibility Docs](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)

3. **Packaging**: The `org.jetbrains.compose` Gradle plugin provides native distribution tasks that wrap `jpackage` to produce self-contained, installable binaries (`.exe`, `.msi`) with bundled JRE. [Native Distributions Guide](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html)

4. **Project Structure Update**: As of May 2026, the KMP wizard uses a new default project structure aligned with Android Gradle Plugin 9.0 conventions. Existing projects should migrate to avoid future compatibility issues. [Kotlin Blog](https://blog.jetbrains.com/kotlin/2026/05/new-kmp-default-structure/)

5. **Build Tasks**: Run with `./gradlew :composeApp:run` (local) or `./gradlew :composeApp:packageMsi` (Windows MSI). [CellUtils Tutorial](https://blog.cellutils.com/post/2026-02-26-creating-a-desktop-app-with-jetpack-compose-compose-multiplatform/)

---

### 2. Compose Desktop Tray API

1. **Capabilities**: The `Tray` composable provides system tray icon, tooltip, context menu (`Item`, `CheckboxItem`, `Separator`, `Menu`), and three notification types: `notify`, `warn`, `error`. [Desktop API Docs](https://kotlinlang.org/docs/multiplatform/compose-desktop-components.html) [Tray Tutorial](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Tray_Notifications_MenuBar_new/README.md)

2. **Limitations - Windows**: 
   - **Notification Dependency**: Cannot send notifications without creating a `Tray` composable first (Issue #2732). A Tray must exist in the component hierarchy. [Issue #2732](https://github.com/JetBrains/compose-jb/issues/2732)
   - **SystemTray Issues**: Uses AWT `SystemTray` which has broken behaviors on Windows: no CJK font support, no HiDPI support, outdated `PopupMenu`. [Issue #3684](https://github.com/JetBrains/compose-multiplatform/issues/3684)
   - **Dynamic Updates**: Tray icon, menu, and tooltip do not update while the tray menu is open (Issue #1679). [Issue #1679](https://github.com/JetBrains/compose-multiplatform/issues/1679)
   - **Positioning**: No built-in API to get tray icon screen position for popup alignment; requires platform-specific workarounds. [Issue #3965](https://github.com/JetBrains/compose-multiplatform/issues/3965)

3. **Best Practices**: 
   - Use `rememberTrayState()` for state management
   - For tray-only apps, the window can be hidden but must exist
   - Consider third-party libraries if advanced features are needed

---

### 3. UDP Broadcast on Windows with Multiple NICs

1. **Core Issue**: On Windows, UDP datagrams sent to `255.255.255.255` are **only transmitted on the default route's interface**, not all NICs. This is a Windows networking stack behavior (BSD-derived). [ubihazard/broadcast](https://github.com/ubihazard/broadcast) [WinIPBroadcast](https://github.com/dechamps/WinIPBroadcast)

2. **Solution Pattern**: Enumerate all `NetworkInterface` instances via `NetworkInterface.getNetworkInterfaces()`, then for each non-loopback, non-down interface, send the broadcast to its **subnet-specific broadcast address** (e.g., `192.168.1.255` for subnet `192.168.1.0/24`). [Baeldung Guide](https://www.baeldung.com/java-broadcast-multicast) [Java NetworkInterface Docs](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/NetworkInterface.html)

3. **Java Implementation**:
   ```java
   Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
   while (interfaces.hasMoreElements()) {
       NetworkInterface ni = interfaces.nextElement();
       if (!ni.isLoopback() && ni.isUp()) {
           for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
               InetAddress broadcast = ia.getBroadcast();
               if (broadcast != null) {
                   // Send UDP packet to broadcast address on this interface
               }
           }
       }
   }
   ```

4. **Known Issues**: 
   - `NetworkInterface.getNetworkInterfaces()` may return many virtual/adapter entries on Windows 7+; filter for physical interfaces only. [StackOverflow](https://stackoverflow.com/questions/5953460/can-anyone-explain-why-java-getnetworkinterfaces-returns-so-many-interfaces-on-w)
   - Binding socket to specific NIC requires `DatagramSocket.bind()` before sending. [StackOverflow](https://stackoverflow.com/questions/12742733/java-set-choose-specific-nic-from-multiple-udp)

5. **Workaround Libraries**: For global broadcast (`255.255.255.255` on all interfaces), consider native helpers like WinIPBroadcast or the `ubihazard/broadcast` Java library. [ubihazard/broadcast](https://github.com/ubihazard/broadcast)

---

### 4. WiZ Bulb Protocol

1. **Protocol Stability**: The local UDP JSON protocol remains fundamentally unchanged. Ports: **38899** (commands to bulbs), **38900** (bulb status broadcasts). No authentication required; enable "Allow local communication" in official WiZ app. [pywizlight](https://github.com/sbidy/pywizlight)

2. **Recent Firmware Updates**: 
   - **v1.32.0**: Music Sync support for Wi-Fi+Bluetooth devices (model ID > 100000)
   - **v1.33.0**: Improved reconnection speed for large installations, new configuration options
   - **v1.33.1**: Security hotfix for Wi-Fi only devices
   - **v1.34.0**: Additional features for Wi-Fi+Bluetooth devices
   [WiZ Firmware Release Notes](https://faq.wizconnected.com/hc/bs/7-wiz-v2/section/182-firmware-release-notes/)

3. **Edge Cases & Gotchas**:
   - **UDP Connection Leaks**: Improperly closed UDP sockets/datagram endpoints cause timeouts after exactly 13 seconds (pywizlight retry limit). Always close sockets in a `try-finally` or use try-with-resources. [Home Assistant PR #168456](https://github.com/home-assistant/core/pull/168456)
   - **Push Update Flooding**: Bulbs sending `syncPilot` push updates can generate thousands of errors if the entity doesn't properly report color mode. Implement rate limiting or debouncing. [Home Assistant Issue #169270](https://github.com/home-assistant/core/issues/169270)
   - **Scene ID Variability**: Scene IDs vary across firmware versions; query `getDevInfo` and cross-reference with [pywizlight scenes.py](https://github.com/sbidy/pywizlight/blob/master/pywizlight/scenes.py) for canonical mapping. [AGENTS.md §3.5](https://github.com/sbidy/pywizlight)
   - **Extended Colors**: New bulb models support RGBW, RGBWW, individual white LED control. Ensure your app handles these extended color spaces. [sjhorn/wizlight](https://github.com/sjhorn/wizlight)

4. **Security Note**: Some firmware versions (e.g., ESP24_SHRGBW_01 v1.28.0) may accept self-signed certificates for MQTT, but this capability can be broken by firmware updates. [pywizlight Issue #155](https://github.com/sbidy/pywizlight/issues/155)

---

### 5. Gradle Build Optimizations for KMP Windows Targets

1. **Incremental Compilation**: Enabled by default for Kotlin/JVM. Tracks classpath changes to recompile only affected files. Works with Gradle's build cache. [Kotlin Docs](https://kotlinlang.org/docs/gradle-compilation-and-caches.html)

2. **Build Cache**: Content-addressable storage skips redundant work. KMP projects have cache invalidation pitfalls (cinterop tasks, expect/actual resolution, non-relocatable paths). Proper configuration can drop CI times by **65%**. [MVP Factory Deep Dive](https://mvpfactory.io/blog/gradle-build-cache-deep-dive-content-addressable-storage-remote-cache/) [DEV Community](https://dev.to/software_mvp-factory/gradle-at-scale-configuration-cache-build-cache-and-the-composite-build-patterns-that-cut-our-1p8)

3. **Configuration Cache**: Reduces build configuration time. Enable with `org.gradle.unsafe.configuration-cache=true` in `gradle.properties`. [Gradle Performance Guide](https://docs.gradle.org/current/userguide/performance.html)

4. **Composite Builds**: Share dependencies between projects to avoid duplicate resolution. Combined with build cache, can cut KMP CI from 45 to 12 minutes (73% reduction).

5. **JVM Heap**: Increase Gradle heap for large projects: `org.gradle.jvmargs=-Xmx3g` in `gradle.properties`. [Kotlin Native Compilation Tips](https://github.com/jetbrains/kotlin-web-site/blob/master/docs/topics/native/native-improving-compilation-time.md)

6. **Plugin Updates**: Keep Kotlin, Compose, and Android plugins updated for performance improvements. Outdated plugins significantly slow builds.

7. **Container Builds**: In CI/containers, persist the `~/.konan` directory between builds or redefine its location via `konan.data.dir` Gradle property to avoid re-downloading dependencies. [Kotlin Docs](https://kotlinlang.org/docs/native-improving-compilation-time.html)

---

### 6. jpackage for Windows MSI Packaging

1. **Current State**: `jpackage` is the standard tool for generating platform-specific installers (`.exe`, `.msi` for Windows). Application packages **must be built on the target platform** - no cross-compilation support. [Oracle jpackage Docs JDK 25](https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html) [Oracle jpackage Docs JDK 21](http://docs.oracle.com/en/java/javase/21/jpackage/packaging-overview.html)

2. **JDK 21 Issues**:
   - **[JDK-8326447]**: jpackage creates Windows installers that **cannot be signed** with signtool. Error: `0x800700C1` (ERROR_BAD_EXE_FORMAT). Affects JDK 17 and 21. [Bug Report](https://bugs.openjdk.org/browse/JDK-8326447) [Commit Fix](https://github.com/openjdk/jdk/commit/267d69bed6265ec2820f17eb7534ec64d80ad093)
   - **Workaround**: Use custom `msiwrapper.exe` resource file. Place `installer.exe` in the resource directory and jpackage will use it instead of the default. [PR #23732](https://github.com/openjdk/jdk/pull/23732)
   - **Status**: Fixes are being committed to OpenJDK; check if your JDK version includes the patch.

3. **WiX Toolset Requirement**: 
   - jpackage requires **WiX Toolset v3** for building `.exe` and `.msi` packages on Windows. [Oracle Docs](https://docs.oracle.com/en/java/javase/21/jpackage/packaging-overview.html)
   - **Critical**: WiX v3 is **no longer actively maintained**. WiX v4 is available but **not compatible** with jpackage (JDK-8319457). [Bug Report](https://bugs.openjdk.org/browse/JDK-8319457)
   - **Action Required**: Install WiX Toolset v3.x explicitly. Do not upgrade to v4.

4. **Platform Enforcement**: Recent commits enforce supported platform checks for MSI bundles (8150442). Ensure your build environment meets minimum Windows version requirements. [Commit](https://github.com/openjdk/jdk/commit/e7157d174c19a3562c4bf19760cb1de13cb0e)

5. **Compose Integration**: The Compose Gradle plugin wraps jpackage and provides `packageMsi` task. Configure via `jpackage { ... }` block in `build.gradle.kts`. [DeepWiki](https://deepwiki.com/JetBrains/compose-multiplatform/3.4-native-packaging-and-distribution)

---

## Sources

### Kept (Authoritative & Relevant)
- [Release 1.11.0 - JetBrains/compose-multiplatform](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.11.0) — Compose Multiplatform latest stable version
- [Native distributions | Kotlin Multiplatform Documentation](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) — Official packaging guide
- [Compatibility and versions | Kotlin Multiplatform Documentation](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) — Platform support matrix
- [A New Default Project Structure for Kotlin Multiplatform | The Kotlin Blog](https://blog.jetbrains.com/kotlin/2026/05/new-kmp-default-structure/) — Project structure changes May 2026
- [Desktop-only API | Kotlin Multiplatform Documentation](https://kotlinlang.org/docs/multiplatform/compose-desktop-components.html) — Tray API official docs
- [Tray_Notifications_MenuBar_new Tutorial](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Tray_Notifications_MenuBar_new/README.md) — Tray usage examples
- [Issue #2732 - Cannot display notification](https://github.com/JetBrains/compose-jb/issues/2732) — Tray notification limitation
- [Issue #3684 - SystemTray Enhancement](https://github.com/JetBrains/compose-multiplatform/issues/3684) — Windows SystemTray issues
- [Issue #1679 - Tray icon not updating](https://github.com/JetBrains/compose-multiplatform/issues/1679) — Dynamic update limitation
- [Broadcasting and Multicasting in Java - Baeldung](https://www.baeldung.com/java-broadcast-multicast) — UDP broadcast patterns
- [NetworkInterface (Java SE 17) - Oracle Docs](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/NetworkInterface.html) — Java NIC enumeration API
- [ubihazard/broadcast](https://github.com/ubihazard/broadcast) — Windows UDP broadcast on all interfaces
- [WinIPBroadcast](https://github.com/dechamps/WinIPBroadcast) — Global IP broadcast helper
- [WiZ Firmware Release Notes](https://faq.wizconnected.com/hc/bs/7-wiz-v2/section/182-firmware-release-notes/) — Official firmware changes
- [Home Assistant PR #168456](https://github.com/home-assistant/core/pull/168456) — UDP connection timeout fix
- [Home Assistant Issue #169270](https://github.com/home-assistant/core/issues/169270) — Push update flooding
- [sjhorn/wizlight](https://github.com/sjhorn/wizlight) — Dart library with extended color support
- [Gradle Compilation and Caches](https://kotlinlang.org/docs/gradle-compilation-and-caches.html) — Incremental compilation
- [MVP Factory Build Cache Deep Dive](https://mvpfactory.io/blog/gradle-build-cache-deep-dive-content-addressable-storage-remote-cache/) — 65% CI time reduction
- [Gradle Performance Guide](https://docs.gradle.org/current/userguide/performance.html) — Configuration cache, parallel builds
- [jpackage Packaging Overview JDK 25](https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html) — Official jpackage docs
- [jpackage Packaging Overview JDK 21](http://docs.oracle.com/en/java/javase/21/jpackage/packaging-overview.html) — JDK 21 specific docs
- [JDK-8326447 - jpackage MSI signing issue](https://bugs.openjdk.org/browse/JDK-8326447) — Critical Windows packaging bug
- [JDK-8319457 - WiX v4 incompatibility](https://bugs.openjdk.org/browse/JDK-8319457) — WiX Toolset requirement
- [PR #23732 - Custom msiwrapper.exe](https://github.com/openjdk/jdk/pull/23732) — Workaround for signing issue

### Dropped (Redundant/SEO/Low Relevance)
- README.md files (redundant with official docs)
- Generic GitHub repository pages (prefer specific docs/issues)
- Blog posts without unique technical insights
- Old StackOverflow answers superseded by newer information

---

## Gaps

1. **WiX Toolset v3 Download**: The exact download location and installation steps for WiX Toolset v3 (required by jpackage) were not found in the search results. Need to verify current availability.
   - **Next Step**: Search for "WiX Toolset 3.11 download" or check [wixtoolset.org](https://wixtoolset.org)

2. **Compose 1.11.0 Windows arm64 Stability**: No specific reports found on Windows arm64 performance or known issues with Compose Desktop on ARM64 Windows devices.
   - **Next Step**: Check JetBrains issue tracker for arm64-specific bugs

3. **jpackage JDK 21 Fix Timeline**: Unclear when JDK-8326447 fixes will be backported to mainstream JDK distributions (Temurin, etc.).
   - **Next Step**: Check Adoptium/Temurin release notes for jpackage fixes

---

## External Factors Affecting Windows Compilation

| Factor | Impact | Mitigation |
|--------|--------|------------|
| **JDK 21 jpackage signing bug** (JDK-8326447) | MSI installers cannot be code-signed | Use JDK with fix, or custom msiwrapper.exe |
| **WiX Toolset v3 requirement** (JDK-8319457) | jpackage fails with WiX v4 | Install WiX Toolset v3.x explicitly |
| **Multi-NIC broadcast behavior** | Discovery fails on non-default NICs | Enumerate NetworkInterface, broadcast per subnet |
| **Tray API limitations** | Notifications require Tray composable | Design around current constraints |
| **SystemTray AWT issues** | CJK fonts, HiDPI broken on Windows | Consider custom tray implementation |
| **Gradle cache invalidation** | KMP builds slower than expected | Configure build cache properly |

**Recommendation**: For production Windows builds, use **JDK 17** (LTS) with jpackage until JDK 21 signing issues are resolved in your JDK distribution, or apply the custom msiwrapper.exe workaround. Always install **WiX Toolset v3.x** for MSI packaging.
