# Can a LAN-controlling app reach its devices from the background on Android 17?

Research note, 2026-10-15. Scope: answer the five questions in `.scratch/issues/silent-fire-failure.md`
(follow-up section) from primary sources. No code changes, no builds, no device access.

**Method / limits.** Everything below is from official Android docs, AOSP source (read through AOSP
mirrors of `frameworks/base` and `packages/modules/Connectivity` at `main`/branch-17 — the mirrors
preserve AOSP history and content), or from real apps' code and issue trackers. Where a mirror URL is
given, the canonical AOSP path is the same file under
`https://android.googlesource.com/platform/...`. Anything I could not confirm on such a source is
labelled **SPECULATIVE**. AOSP `main` is *newer* than the shipping Android 17 build on the test
device; that gap matters for §1.

---

## 0. Executive summary

1. **The documented rule is a UID-scoped runtime permission, not a foreground rule.** Android 17 blocks
   local-network traffic by default for apps targeting SDK 37+, unless the app holds
   `ACCESS_LOCAL_NETWORK`; the docs sell that path as "broad, **persistent** access to the local
   network" for "home automation or IoT device management".
   [LNP page](https://developer.android.com/privacy-and-security/local-network-permission) ·
   [Android 17 blog](https://android-developers.googleblog.com/2026/06/Android-17.html)
2. **In AOSP the enforcement check has no foreground/proc-state input.** The kernel BPF decision is
   `is_local_network_access_blocked(uid)` → the UID's `PERMISSION_BIT_ACCESS_LOCAL_NETWORK` bit (or the
   legacy blocked-UID map). App-op `OP_ACCESS_LOCAL_NETWORK` is defined with
   `setPermission(ACCESS_LOCAL_NETWORK)` and default mode `MODE_ALLOWED`; `MODE_FOREGROUND`
   ("while-in-use") capabilities exist only for location, camera and microphone.
   [netd.c](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/bpf/progs/netd.c) ·
   [AppOpsManager.java (mirror)](https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/java/android/app/AppOpsManager.java) ·
   [AppOps.md](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/AppOps.md)
3. **`ACCESS_LOCAL_NETWORK` is a plain `dangerous` permission with no background variant** (no
   `android:backgroundPermission` attribute — contrast `ACCESS_FINE_LOCATION`, `RECORD_AUDIO`,
   `CAMERA`, `BODY_SENSORS`, which all have one). There is therefore *no* documented "only while using
   the app" state for it.
   [AndroidManifest.xml (mirror)](https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/res/AndroidManifest.xml)
4. **So on paper a granted app may talk to the LAN from the background, and `EPERM` is still the
   documented denial code for UDP** — the two facts in our log. The measured behaviour (denied while
   backgrounded/screen off, allowed in the foreground) is *not explained* by the documented model. The
   cause is unproven; §6 lists the two experiments and the exact `adb` commands that distinguish the
   candidates, and the leading candidate (an effective grant that is foreground-scoped — e.g. app-op
   `mode=foreground` for `android:access_local_network`) is **SPECULATIVE**.
5. **No platform mechanism is documented as holding local-network access across a background
   delivery.** The alarm's temporary allowlist is a ~10 s *power* exemption (wake locks, and — for exact
   alarms — foreground-service start); it says nothing about networking, and jobs/WorkManager get no
   such allowlist at all. §3.

---

## 1. What exactly is the Android 17 local-network rule?

### 1.1 The gated operations and the permission

| App low-level operation | Permission required | Source |
| --- | --- | --- |
| Outgoing TCP, accepting TCP, sending/receiving UDP unicast/multicast/broadcast | yes | [LNP page](https://developer.android.com/privacy-and-security/local-network-permission) |

"These restrictions are implemented deep in the networking stack, and thus they apply to **all
networking APIs**… sockets created in the platform or managed code, networking libraries like Cronet
and OkHttp, and any APIs implemented on top of those."
[LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

Exceptions: traffic to a local DNS server on port 53, and the system Output Switcher picker. [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

"Local" is defined (for this feature) as: any IP network on a **broadcast-capable** interface (Wi-Fi,
Ethernet), excluding cellular and VPN; IPv4 `169.254/16`, `100.64.0.0/10` (CGNAT), RFC1918
(`10/8`, `172.16/12`, `192.168/16`); IPv6 link-local, directly-connected routes, Thread stub networks,
multiple subnets; plus multicast `224.0.0.0/4`, `ff00::/8` and `255.255.255.255`. Names with a `.local`
suffix also require the permission. Our target, `192.0.2.11`, is squarely local.
[Local Network Definition](https://developer.android.com/privacy-and-security/local-network-definition) ·
[LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

### 1.2 Enforcement by target SDK

| Aspect | Android 16 | Android 17 |
| --- | --- | --- |
| targetSdk | 36 | 37+ |
| Permission | temporarily `NEARBY_WIFI_DEVICES` | `ACCESS_LOCAL_NETWORK` |
| Default access | open | "Local network is blocked by default for all apps that update their target SDK" |

[LNP page](https://developer.android.com/privacy-and-security/local-network-permission) ·
[behavior changes for Android 17](https://developer.android.com/about/versions/17/behavior-changes-17)

Legacy apps (targetSdk < 37): "Apps with INTERNET permission receive an implicit permission grant for
`ACCESS_LOCAL_NETWORK`, allowing them to retain access. This is temporary and will be blocked by
default once app bumps target SDK to 37." Also: "Don't request `ACCESS_LOCAL_NETWORK` at runtime prior
to targeting SDK 37." [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

**Repo observation that matters for interpreting our log:** this checkout targets SDK 36
(`gradle/libs.versions.toml`: `android-targetSdk = "36"`) and
`composeApp/src/androidMain/AndroidManifest.xml` declares only `INTERNET`, `ACCESS_WIFI_STATE`,
`VIBRATE` — it does not declare `ACCESS_LOCAL_NETWORK`. So the device build that produced
`ACCESS_LOCAL_NETWORK: granted=true` was either a build with the target-SDK-37 bump and the manifest
declaration (the class of change ADR-0002's follow-up anticipates), or a legacy build receiving the
*implicit* grant (which the docs describe as a visible "Allow to keep app working" compatibility grant,
see §1.5). Which one it was changes the diagnosis in §6 — it must be recorded with the next experiment.

### 1.3 Is it foreground-only? — no, per docs and AOSP

* The documented reason to take the runtime permission is "broad, **persistent** access", for home
  automation/IoT. [LNP page](https://developer.android.com/privacy-and-security/local-network-permission) ·
  [Android 17 blog](https://android-developers.googleblog.com/2026/06/Android-17.html)
* No official page states any foreground condition for `ACCESS_LOCAL_NETWORK`; grepping the LNP page,
  the Android 17 behaviour-changes pages and the release notes turns up no "foreground"/"background
  service" condition tied to the permission itself.
  [LNP page](https://developer.android.com/privacy-and-security/local-network-permission) ·
  [behavior-changes-17](https://developer.android.com/about/versions/17/behavior-changes-17) ·
  [release notes](https://developer.android.com/about/versions/17/release-notes)
* The permission declaration is `android:protectionLevel="dangerous"` with no
  `android:backgroundPermission` attribute — i.e. no split foreground/background grant like
  `ACCESS_FINE_LOCATION`→`ACCESS_BACKGROUND_LOCATION`, `RECORD_AUDIO`→`RECORD_BACKGROUND_AUDIO`,
  `CAMERA`→`BACKGROUND_CAMERA`, `BODY_SENSORS`→`BODY_SENSORS_BACKGROUND`.
  [AndroidManifest.xml (mirror)](https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/res/AndroidManifest.xml)
* The corresponding app-op is declared as:
  `new AppOpInfo.Builder(OP_ACCESS_LOCAL_NETWORK, OPSTR_ACCESS_LOCAL_NETWORK, "ACCESS_LOCAL_NETWORK", MODE_ERRORED).setPermission(ACCESS_LOCAL_NETWORK).setDefaultMode(MODE_ALLOWED).build()` —
  i.e. tied to the permission, default allowed, not a while-in-use op.
  [AppOpsManager.java (mirror, ~line 3653)](https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/java/android/app/AppOpsManager.java)
* `MODE_FOREGROUND` semantics: "Allow the access but only if the app is currently in the foreground";
  the process capabilities that resolve it are only foreground **location**, **camera** and
  **microphone** (`PROCESS_CAPABILITY_FOREGROUND_LOCATION/CAMERA/MICROPHONE`), supplied by
  `ActivityManagerService` for `PROCESS_STATE_TOP`/`PERSISTENT` and — for
  `PROCESS_STATE_FOREGROUND_SERVICE` — by the service's declared `foregroundServiceType`. There is no
  local-network capability.
  [AppOps.md](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/AppOps.md)

### 1.4 What the kernel actually checks

`packages/modules/Connectivity/bpf/progs/netd.c`:

```c
function bool is_local_network_access_blocked(const uint32_t uid) {
    ... bpf_permission_propagation_enabled_map ...
    if (permissionPropagationEnabled && *permissionPropagationEnabled) {
        if (is_system_or_root(uid)) return false;
        if (get_chunk_permissions(uid) & PERMISSION_BIT_ACCESS_LOCAL_NETWORK) return false;
    } else {
        if (is_system_uid(uid)) return false;
        bool* block_local_net = bpf_local_net_blocked_uid_map_lookup_elem(&uid);
        if (!block_local_net) return false;      // uid not in map
        if (!*block_local_net) return false;
    }
    return true;
}
```

No proc state, no foreground term, no alarm/allowlist term. The only inputs are the UID's permission
bit (modern path) or the legacy blocked-UID map. The endpoint policy map
(`local_net_access_map`, keyed by interface + protocol + port + remote address) and the picker
allowlist (`local_net_uid_host_allowlist_map`) are only consulted *after* the UID is deemed unpermitted,
so they cannot block a permitted app.
[netd.c (AOSP)](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/bpf/progs/netd.c) ·
same file as read via
[CalyxOS mirror](https://gitlab.com/CalyxOS/platform_packages_modules_Connectivity/-/raw/f1965cbb229d3aa785288a554611fb6239debd57/bpf/progs/netd.c)

The framework side populates those maps:

* `PermissionMonitor` registers a BPF map through `PermissionManagerLocal.registerBpfMap(...)` for a
  monitored permission list that includes `ACCESS_LOCAL_NETWORK`, with the bit
  `PERMISSION_BPF_MAP_BIT_ACCESS_LOCAL_NETWORK`; the legacy path adds/removes the UID from
  `local_net_blocked_uid_map` based on `checkPermissionForPreflight(ACCESS_LOCAL_NETWORK)`.
  [PermissionMonitor.java (mirror)](https://raw.githubusercontent.com/CalyxOS/platform_packages_modules_Connectivity/f1965cbb229d3aa785288a554611fb6239debd57/service/src/com/android/server/connectivity/PermissionMonitor.java)
  (canonical: `packages/modules/Connectivity/service/src/com/android/server/connectivity/PermissionMonitor.java`)
* `BpfNetMaps` owns the maps and their generation-ID-based socket cache invalidation, and exposes
  `addLocalNetAccess(...)`/`removeLocalNetAccess(...)` for the per-interface/endpoint policy and the
  picker allowlist; its dumpsys prints `sLocalNetAccessMap (default is true meaning global)`,
  `sLocalNetBlockedUidMap`, `sLocalNetUidHostAllowlistMap`.
  [BpfNetMaps.java (mirror)](https://raw.githubusercontent.com/CalyxOS/platform_packages_modules_Connectivity/f1965cbb229d3aa785288a554611fb6239debd57/service/src/com/android/server/BpfNetMaps.java)

**Conclusion, §1:** nothing in the documented model or in AOSP `main` makes background local-network
access conditional on being in the foreground. "Granted" is supposed to mean "granted, including from
the background".

### 1.5 The one nearby thing that *is* foreground/background-shaped

AOSP's PermissionController (Android 17) has server-side strings for a **compatibility grant** on the
Nearby Devices page:

* `app_permission_button_allow_for_compatibility` = **"Allow to keep app working"**
* `allow_for_compatibility_nearby_devices_footer` = "**Allow to keep app working** — For an app to keep
  working, it may be allowed to access your local network and connect with devices on this network only.
  The app can't connect to devices using Bluetooth and other technologies unless you allow it to find
  and connect to all nearby devices."
* The same strings file still has the generic radios `Allow all the time`, `Allow only while using the
  app`, `Ask every time`, `Don't allow` (shared by location-style permission pages).
  [PermissionController strings (mirror)](https://raw.githubusercontent.com/GrapheneOS/platform_packages_modules_Permission/17/PermissionController/res/values/strings.xml)

This is the user-visible form of the *implicit legacy grant* (GrapheneOS' own reply in
[this thread](https://discuss.grapheneos.org/d/36862-nearby-devices-allow-to-keep-app-working-confusion):
"Local network access was added to the permission in Android 17 which is why there's a compatibility
mode granted by default"). It is about *which* nearby capabilities are granted (LAN only vs LAN +
Bluetooth), **not** a documented "while in use" variant. Whether the grant the device shows for our app
is a normal "Allow all the time" grant or one of these variants cannot be told from
`granted=true` alone — §6.

### 1.6 The error codes

* "If a local network access request fails due to missing permission: TCP Connections will typically
  result in a **timeout error**. UDP errors and general permission denials will typically result in an
  **EPERM** error code." [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)
* Native code can ask: `android_getnetworkblockedreason(int sockfd)` returns
  `ANDROID_NETWORK_BLOCKED_REASON_LNP` "Packet blocked by Local Network Protection (LNP)" (and clears the
  record). [Android NDK networking reference](https://developer.android.com/ndk/reference/group/networking)
* Chromium's integration uses exactly that mapping: on `sendto()` returning `EPERM`/`EACCES` it calls
  `android_getnetworkblockedreason()` and reports `ERR_LOCAL_NETWORK_PERMISSION_MISSING`.
  [chromium commit 7c1ae43](https://github.com/chromium/chromium/commit/7c1ae435e6a73bef1b033e63863f240dc934665b) ·
  [network_library.cc](https://chromium.googlesource.com/chromium/src/+/refs/heads/lkgr/net/android/network_library.cc)

**So `EPERM` matches the documented denial for UDP — but `EPERM` is produced by the platform's
kernel-side path, which (per §1.4) is supposed to be permission-only.** Which means either the UID's
LNP permission bit was not set at 16:07:34, or this device build enforces something AOSP `main` does not
show. Both are testable; see §6.

**SPECULATIVE** (not verified against a kernel or a shipping build): the app-visible `EPERM` comes from
an LSM-style check on the socket while the cgroup BPF program in `netd.c` is what records
`DROP_REASON_LNP` in the socket's storage (the cgroup `sendmsg4/udp4_sendmsg` hooks themselves just
return `BPF_ALLOW`). Consequence of that distinction: an `EPERM` on `sendto` is much more specific than
a plain packet drop (an iptables or netd UID-rule drop is silent for UDP), so the log line really does
point at LNP-style enforcement rather than at data-saver/standby packet dropping.
[netd.c (AOSP)](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/bpf/progs/netd.c)

---

## 2. Does a foreground service restore local-network access?

**Plainly: no primary source says an FGS is, or ever was, the thing that grants local-network access.**
The documented gates are the runtime permission and the system pickers (§1.1–1.2); `AppOps.md`'s
while-in-use capability list does not contain a local-network capability (§1.3); and `netd.c`'s check
does not read any service state (§1.4). If the permission is effective, an FGS is not needed; if it is
not effective, nothing in the docs promises an FGS will fix it.

That said, an FGS is the only app-side lever that changes the app's *foreground-ness*, so if the
measured block is a proc-state effect (leading hypothesis in §6), an FGS is the instrument that would
neutralise it — **and that has to be measured on the device, not assumed. [SPECULATIVE]**

If it is measured to work, the mechanics worth knowing:

| Option | Manifest | Runtime prerequisites | Cost / limit | Source |
| --- | --- | --- | --- | --- |
| `shortService` | `foregroundServiceType="shortService"`, no type permission | none | ~3 min max; cannot start other FGS; not sticky | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) |
| `connectedDevice` | `foregroundServiceType="connectedDevice"` + `FOREGROUND_SERVICE_CONNECTED_DEVICE` | at least one of: declare `CHANGE_NETWORK_STATE`, `CHANGE_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `NFC`, `TRANSMIT_IR`; **or** hold `BLUETOOTH_CONNECT`/`ADVERTISE`/`SCAN`/`UWB_RANGING`; **or** USB permission | semantic fit for "interactions with external devices" | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) |
| `dataSync` / `specialUse` | respective type + permission | `dataSync` has background-start limits; `specialUse` needs a justification for Play review | broader than needed | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) |

Note for this app: it already declares `ACCESS_WIFI_STATE`, which is **not** on the `connectedDevice`
prerequisite list; satisfying `connectedDevice` would mean adding `CHANGE_NETWORK_STATE` or
`CHANGE_WIFI_STATE`. `shortService` needs no new permission at all.
([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), and
`composeApp/src/androidMain/AndroidManifest.xml` in this repo.)

Starting the service from the alarm receiver is legitimate: the FGS background-start exemptions include
"Your app invokes an exact alarm to complete an action that the user requests", and the AlarmManager
reference for `setExactAndAllowWhileIdle`/`setAlarmClock` says alarms scheduled through those APIs "will
be allowed to start a foreground service even if the app is in the background".
[FGS background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) ·
[AlarmManager](https://developer.android.com/reference/android/app/AlarmManager)

Cost: an FGS must be started with a notification. For a fire-and-forget 100 ms command that is a
notification blip on every scheduled run; `shortService` shrinks the window but does not remove the
notification. Whether the notification is visible when the user has denied `POST_NOTIFICATIONS` was not
verified here — **SPECULATIVE**.

Also note what FGS types do *not* change: they cannot be used for body-sensor/camera/mic/location
while-in-use permissions from the background, and the docs list no networking prerequisite of that
kind — i.e. this exception list is about *those* permissions, not about local network.
[FGS background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)

---

## 3. Is there a supported way to hold access across a delivery?

### 3.1 What the alarm's temporary allowlist is

* `setAndAllowWhileIdle` / `setExactAndAllowWhileIdle` are documented as: "When the alarm is dispatched,
  the app will also be added to the system's temporary power exemption list for approximately 10 seconds
  to allow that application to acquire further wake locks in which to complete its work."
  [AlarmManager](https://developer.android.com/reference/android/app/AlarmManager)
* `setExactAndAllowWhileIdle` and `setAlarmClock` add: "Alarms scheduled via this API will be allowed to
  start a foreground service even if the app is in the background."
  [AlarmManager](https://developer.android.com/reference/android/app/AlarmManager)
* The public allowlist concept is explicitly about *running*, not networking: "While an app is on the
  allowlist, it can launch services without limitation, and its background services are permitted to
  run." Nowhere is network — let alone local network — mentioned.
  [Background execution limits](https://developer.android.com/about/versions/oreo/background)
* The machinery behind the `android:broadcast.temporaryAppAllowlistDuration=10000` our `dumpsys alarm`
  showed: `BroadcastOptions.setTemporaryAppAllowlist(duration, type, reasonCode, reason)` (hidden API,
  `@RequiresPermission(CHANGE_DEVICE_IDLE_TEMP_WHITELIST)`); types come from
  `PowerExemptionManager`: `TEMPORARY_ALLOW_LIST_TYPE_FOREGROUND_SERVICE_ALLOWED` (= 0, "Allow the temp
  allow list behavior, plus allow foreground service start from background"),
  `..._FOREGROUND_SERVICE_NOT_ALLOWED`, `APP_FREEZING_DELAYED`.
  [BroadcastOptions.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/BroadcastOptions.java) ·
  [PowerExemptionManager](https://developer.android.com/reference/android/os/PowerExemptionManager)
* In `AlarmManagerService` the duration is `DEFAULT_ALLOW_WHILE_IDLE_ALLOWLIST_DURATION = 10 * 1000`
  (device-config `allow_while_idle_whitelist_duration`) for all three bundles; the difference is the
  type/reason: exact alarms (`mOptsWithFgs`) and alarm clocks use
  `TEMPORARY_ALLOW_LIST_TYPE_FOREGROUND_SERVICE_ALLOWED` (reasons
  `REASON_ALARM_MANAGER_WHILE_IDLE` / `REASON_ALARM_MANAGER_ALARM_CLOCK`), non-exact allow-while-idle
  alarms use `..._FOREGROUND_SERVICE_NOT_ALLOWED`; background-activity launches are explicitly disabled
  on these bundles (`setPendingIntentBackgroundActivityLaunchAllowed(false)`).
  [AlarmManagerService.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/apex/jobscheduler/service/java/com/android/server/alarm/AlarmManagerService.java)
  — read through the AOSP mirror, grepping `setTemporaryAppAllowlist`,
  `DEFAULT_ALLOW_WHILE_IDLE_ALLOWLIST_DURATION`, `mOptsWithFgs`.

**Answer to "how long / what does it cover":** ~10 s, by default, for all alarm variants (no separate
alarm-clock duration — only a different reason code); it covers wake locks, running the app's code, and
(only for exact alarms / alarm clocks) starting a foreground service. It does **not** cover networking,
and nothing in the docs ties it to local-network access. `setAndAllowWhileIdle` vs
`setExactAndAllowWhileIdle` differ in *whether an FGS may be started* (not-allowed vs allowed);
`setAlarmClock` in *reason code* (and in being a user-visible alarm-clock alarm).
[AlarmManager](https://developer.android.com/reference/android/app/AlarmManager) ·
[AlarmManagerService.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/apex/jobscheduler/service/java/com/android/server/alarm/AlarmManagerService.java)

### 3.2 Does WorkManager grant it?

No. Grepping the jobscheduler sources (`apex/jobscheduler/service/java/com/android/server/job/*`, `JobInfo`, `JobService`, `JobScheduler`, `JobParameters`) for allowlist-related identifiers yields nothing, i.e. jobs do not get the alarm-style temporary allowlist. The WorkManager documentation only promises that "Power management restrictions, such as Battery Saver and Doze, are less likely to affect expedited work", that expedited quota follows the App Standby bucket, and that start can be deferred.
[Define your work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) ·
[AlarmManagerService.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/apex/jobscheduler/service/java/com/android/server/alarm/AlarmManagerService.java)

One adjacent, *documented* background network restriction does exist, and is worth excluding during
diagnosis: app standby buckets affect network access (Restricted → network disabled), and WorkManager
workers are subject to job resource limits.
[Power management resource limits](https://developer.android.com/topic/performance/power/power-details)

**Conclusion, §3:** there is **no documented way to hold local-network access across a delivery**. The
delivery grants power/wake-lock latitude (and, for exact alarms, the right to start an FGS), nothing
more.

---

## 4. What do real LAN-control apps do on Android 16/17?

* **Home Assistant Android companion** — gate everything on the permission, from the UI *and* from
  background components: PR #6878 adds `CheckLocalNetworkPermissionUseCase` to `WebsocketManager.doWork`,
  `SensorWorkerBase` ("Skipping sensor update: ACCESS_LOCAL_NETWORK permission missing") and
  `HighAccuracyLocationService`; when it is missing they post a persistent notification rather than
  attempt the LAN call.
  [PR #6878](https://github.com/home-assistant/android/pull/6878/files) ·
  [CheckLocalNetworkPermissionUseCase.kt](https://raw.githubusercontent.com/home-assistant/android/main/common/src/main/kotlin/io/homeassistant/companion/android/common/util/CheckLocalNetworkPermissionUseCase.kt)
  Their background LAN keepalive is a **WorkManager worker that becomes a foreground service**:
  `WebsocketManager` is a 15-minute periodic unique `CoroutineWorker` that calls
  `setForeground(..., FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)` and then pings every 30 s while it
  should run; the manifest declares `FOREGROUND_SERVICE_REMOTE_MESSAGING`.
  [WebsocketManager.kt](https://raw.githubusercontent.com/home-assistant/android/main/app/src/main/kotlin/io/homeassistant/companion/android/websocket/WebsocketManager.kt) ·
  [AndroidManifest.xml](https://raw.githubusercontent.com/home-assistant/android/main/app/src/main/AndroidManifest.xml)
  Maintainer position on the permission: "any non addressable address is considered local for Android
  and the app won't be able to reach it without the local network permission starting with Android 17 …
  It's not something the app can by-pass" (issue #7034), and on FGS vs background: "Did you test with
  the websocket service enabled … That would give the app a FGS so foregrounded which is more
  permissive, while most users will probably use FCM so background" (PR #7259 — in that thread the
  "more permissive" claim is about **background audio**, *not* local network; do not cite it as LAN
  evidence).
  [#7034](https://github.com/home-assistant/android/issues/7034) · [PR #7259](https://github.com/home-assistant/android/pull/7259)
  Permission plumbing: [PR #6866](https://github.com/home-assistant/android/pull/6866),
  [#5331](https://github.com/home-assistant/android/issues/5331).
* **Meshtastic-Android** — a service cannot prompt, so they chose "warn and proceed, never block": the
  orchestrator checks the permission, logs a warning, and still attempts the TCP connect.
  [PR #6767](https://github.com/meshtastic/Meshtastic-Android/pull/6767) ·
  [PR #6766](https://github.com/meshtastic/Meshtastic-Android/pull/6766) ·
  [MeshServiceOrchestrator.kt](https://raw.githubusercontent.com/meshtastic/Meshtastic-Android/main/core/service/src/commonMain/kotlin/org/meshtastic/core/service/MeshServiceOrchestrator.kt)
* **Flutter** — the official docs add the permission and request it before any Dart socket: "Dart sockets
  operate at the system level and cannot show UI prompts"; a blocked connect yields `SocketException`.
  [Flutter LNP docs](https://docs.flutter.dev/platform-integration/android/local-network-permission) ·
  [flutter#184859](https://github.com/flutter/flutter/issues/184859)
* **Element X Android** — declares `ACCESS_LOCAL_NETWORK` because local homeserver traffic (private IPs,
  mDNS) otherwise fails on Android 17. [PR #7164](https://github.com/element-hq/element-x-android/pull/7164)
* **Home Assistant's own user-visible consequence** is the closest thing to a field answer to our
  question: users on Android 17 get a persistent "Local network access required" notice; the fix offered
  is always *grant the permission* — nothing about foreground services or alarms.
  [#7034](https://github.com/home-assistant/android/issues/7034)

**Pattern:** the ecosystem treats the runtime permission as the whole answer, keeps a *long-lived* FGS
when it needs continuous background LAN presence, and otherwise accepts that background LAN work is
best-effort. Nobody has a supported "hold LAN access across one background delivery" mechanism, and
nobody reports that a short-lived FGS was needed to make a granted app work in the background.

---

## 5. What is the fallback if none of the above works?

The honest position (and what the platform docs actually support):

* A LAN command from a background app whose LNP grant is not effective **cannot work**; the platform's
  only remedies are "grant the permission" (user action, in the foreground) or "use a system picker".
  [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)
* Therefore schedules that must reach a bulb with the screen off are, at best, best-effort, and the
  design must (a) attempt, (b) detect failure, (c) report it, and (d) never pretend otherwise. ADR-0002
  already commits to (c)/(d) for *missed* runs; the in-flight ticket extends it to *fired-but-unreachable*
  runs.
* Bulb-side scheduling stays the only genuinely reliable mechanism — and it is cloud/MQTT-provisioned,
  which ADR-0002 rejects for this app; the local protocol's only scheduling-shaped capability is
  re-activating an existing rhythm (`setPilot {"state": true}`).
  [docs/adr/0002-app-side-android-only-schedules.md](../../docs/adr/0002-app-side-android-only-schedules.md)
* If the failure is a platform defect (the docs promise persistent access; the device denies it), the
  right move is to report it to the LNP feedback channel the docs point at ("Bugs: submit feedback for
  discrepancies in LAN access").
  [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

---

## 6. Two experiments and the commands that decide this (run on the device, not in the repo)

Do these before designing anything. Each outcome kills or confirms one hypothesis, and the whole
recommendation below hinges on them.

**Facts to capture with each run:** build's `targetSdk` (`adb shell dumpsys package com.rtapps.bulbous | grep targetSdk`),
whether the manifest declares `ACCESS_LOCAL_NETWORK`, screen state, app foreground/background, and
whether an FGS is running.

| Command | What it tells you |
| --- | --- |
| `adb shell dumpsys package com.rtapps.bulbous \| grep -A3 -i local_network` | the grant, and whether it is the implicit/compat grant |
| `adb shell cmd appops get com.rtapps.bulbous android:access_local_network` | **decisive for the leading hypothesis**: if it prints `mode=foreground`, the grant is while-in-use and the background denial is explained; `mode=allow` means the OS considers it background-effective |
| `adb shell dumpsys connectivity trafficcontroller \| grep -i -A10 "localNet"` | dumps `sLocalNetAccessMap`, `sLocalNetBlockedUidMap`, `sLocalNetUidHostAllowlistMap` — shows whether our UID is in the blocked map or covered by an endpoint policy ([BpfNetMaps.java](https://raw.githubusercontent.com/CalyxOS/platform_packages_modules_Connectivity/f1965cbb229d3aa785288a554611fb6239debd57/service/src/com/android/server/BpfNetMaps.java)) |
| `adb shell am get-standby-bucket com.rtapps.bulbous` | excludes the documented standby-bucket network restriction ([power limits](https://developer.android.com/topic/performance/power/power-details)) |
| `adb shell dumpsys alarm \| grep -A3 SCHEDULE_ALARM` | confirms the temporary allowlist duration/type per delivery (matches §3.1) |

**Experiment A — is it background-ness or screen-off-ness?** With the screen ON: fire the same alarm
handler while the app is in the background. Then with the screen OFF but the app in the foreground
(e.g. keep the activity visible until the screen times out but do not put it in the background).
If only "background" fails, the hypothesis is proc-state/effective-grant; if only "screen off" fails,
suspect the network/Doze side instead. Documented reference behaviour says neither should fail while the
permission is granted. [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

**Experiment B — does an FGS change it?** In the alarm receiver, start a foreground service
(`shortService` is the cheapest: no new permission — [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)),
send the commands from the service while it is foreground, then stop it. Repeat with the app
backgrounded and the screen off. If the `EPERM` disappears, foreground-equivalence is the fix; if it
does not, an FGS is not the answer and schedules stay foreground-only.

Add a runtime probe so the app can *name* the failure instead of guessing: call the NDK
`android_getnetworkblockedreason(fd)` after a failed `sendto` and log the result —
`ANDROID_NETWORK_BLOCKED_REASON_LNP` means LNP, anything else means a different denial.
[Android NDK networking reference](https://developer.android.com/ndk/reference/group/networking)

---

## 7. Recommended approach for this app

1. **Ship the honest half first (already ticketed).** A fired run whose apply fails must produce exactly
   one report entry plus a notice; one attempt, no retry storm. That is correct under *every* outcome
   above, it is what the platform effectively guarantees, and it removes the "silent no-op" class of
   complaint ADR-0002 exists to prevent. No new permission, no service, no risk.
2. **Do not ship an FGS until Experiment B says it helps.** The docs do not support the idea that an FGS
   restores LAN access, so an FGS would be a guess (a 10-second notification and a new manifest type)
   with a 50/50 payoff. Run the measurement first — the ticket explicitly says "do not guess, do not
   ship a foreground service in this ticket".
3. **If Experiment B succeeds**, the smallest shape is: alarm receiver → start a `shortService` FGS
   (or `connectedDevice` if you are willing to add `CHANGE_NETWORK_STATE`/`CHANGE_WIFI_STATE`) → run the
   existing apply path → stop. Keep the failure report from (1) as the safety net for the cases where
   the FGS cannot start (Doze edge cases, force-stopped app) — the alarm still fires and both paths
   report.
   Trade-offs: a notification blip per run; one more service lifecycle to reason about; a documented
   FGS-start exemption that depends on the alarm being *exact* (see §3.1 — inexact
   `setAndAllowWhileIdle` deliveries get `TEMPORARY_ALLOW_LIST_TYPE_FOREGROUND_SERVICE_NOT_ALLOWED`).
4. **If Experiment B fails**, the design answer is the current one, stated plainly: schedules fire only
   while the app can be effective; backgrounded runs are attempted, reported as
   "fired but could not reach the bulbs", and never retried. Additionally, file the platform bug (LNP
   feedback link) with the Experiment A/B evidence, because the docs promise persistent access for
   granted apps. [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)
5. **Do not add a "keep-alive" always-on FGS for scheduling.** It is the only way to hold continuous
   background LAN presence (that is what Home Assistant's websocket worker does — §4), but for a
   strict-local bulb controller that runs a few times a day it is a permanent notification and a battery
   argument for a handful of events.
6. **Keep the permission plumbing airtight regardless**: declare `ACCESS_LOCAL_NETWORK`, request it in
   the foreground with rationale, and re-surface a persistent, actionable notice when it is missing —
   the exact pattern Home Assistant converged on, and the only lever the user has.
   [#6878](https://github.com/home-assistant/android/pull/6878/files) ·
   [LNP page](https://developer.android.com/privacy-and-security/local-network-permission)

### What would have to be true for schedules to fire reliably with the screen off

Any **one** of these must hold — they are ordered by likelihood given the evidence:

1. The platform honours the granted permission in the background (the documented intent), i.e. the
   observed `EPERM` was a device-build defect or a mis-scoped grant that Experiment A/`appops get`
   explains and can be corrected (user re-grant, or the app moving to the plain, non-foreground grant).
2. An FGS makes the app foreground-equivalent *for this enforcement* on this device (Experiment B), and
   the alarm delivery is allowed to start it (documented for exact alarms — §2/§3.1).
3. The app keeps a long-lived foreground service while schedules are armed (works, but a permanent
   notification — rejected in §7.5).
4. The work is moved off-device onto the bulb (cloud/MQTT `setSchd`, or an existing rhythm re-activated
   locally) — rejected by ADR-0002's strict-local scope, except for rhythm re-activation.

If none of (1)–(3) holds on the device, screen-off schedule reliability is **not achievable for a
strict-local app**, and reporting the failure is the correct product behaviour.

---

## Sources

Official documentation
- Local network permission (Android 16/17, enforcement table, paths, errors, reset counter):
  https://developer.android.com/privacy-and-security/local-network-permission
- Local Network Definition (address ranges, exclusions):
  https://developer.android.com/privacy-and-security/local-network-definition
- Behavior changes: apps targeting Android 17 or higher: https://developer.android.com/about/versions/17/behavior-changes-17
- Behavior changes: all apps on Android 17: https://developer.android.com/about/versions/17/behavior-changes-all
- Android 17 release notes (Beta 2: `ACCESS_LOCAL_NETWORK`): https://developer.android.com/about/versions/17/release-notes
- Android 17 announcement ("broad, persistent access"): https://android-developers.googleblog.com/2026/06/Android-17.html
- `Manifest.permission` reference (`ACCESS_LOCAL_NETWORK`): https://developer.android.com/reference/android/Manifest.permission#ACCESS_LOCAL_NETWORK
- NDK networking (`android_getnetworkblockedreason`, `NetworkBlockedReason`): https://developer.android.com/ndk/reference/group/networking
- Foreground service types (`connectedDevice`, `shortService` prerequisites and limits):
  https://developer.android.com/develop/background-work/services/fgs/service-types
- Restrictions on starting foreground services from the background (exact-alarm exemption):
  https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- AlarmManager reference (10 s temporary power exemption; FGS start from exact alarms):
  https://developer.android.com/reference/android/app/AlarmManager
- PowerExemptionManager (temporary allowlist types): https://developer.android.com/reference/android/os/PowerExemptionManager
- Background execution limits (allowlist = services/wake locks, not networking): https://developer.android.com/about/versions/oreo/background
- Power management resource limits (standby buckets and network): https://developer.android.com/topic/performance/power/power-details
- WorkManager: define your work (expedited quota/priority): https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work
- Flutter: request local network permissions on Android: https://docs.flutter.dev/platform-integration/android/local-network-permission

AOSP source (canonical paths; mirrors used for reading)
- `packages/modules/Connectivity/bpf/progs/netd.c` — `is_local_network_access_blocked(uid)`,
  `should_block_local_network_packets`, `local_net_access_map`, `local_net_blocked_uid_map`:
  https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/bpf/progs/netd.c
  (read via https://gitlab.com/CalyxOS/platform_packages_modules_Connectivity/-/raw/f1965cbb229d3aa785288a554611fb6239debd57/bpf/progs/netd.c)
- `packages/modules/Connectivity/service/src/com/android/server/BpfNetMaps.java`:
  https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/service/src/com/android/server/BpfNetMaps.java
  (read via the same CalyxOS mirror)
- `packages/modules/Connectivity/service/src/com/android/server/connectivity/PermissionMonitor.java`:
  https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/heads/main/service/src/com/android/server/connectivity/PermissionMonitor.java
  (read via the same CalyxOS mirror)
- `frameworks/base/core/res/AndroidManifest.xml` — `ACCESS_LOCAL_NETWORK` declaration; the
  `android:backgroundPermission` contrast cases:
  https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/res/AndroidManifest.xml
- `frameworks/base/core/java/android/app/AppOpsManager.java` — LNP app-op definition:
  https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/core/java/android/app/AppOpsManager.java
- `frameworks/base/core/java/android/app/AppOps.md` — `MODE_FOREGROUND` and the capability list:
  https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/AppOps.md
- `frameworks/base/core/java/android/app/BroadcastOptions.java` — `setTemporaryAppAllowlist`:
  https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/BroadcastOptions.java
- `frameworks/base/apex/jobscheduler/service/java/com/android/server/alarm/AlarmManagerService.java` —
  `DEFAULT_ALLOW_WHILE_IDLE_ALLOWLIST_DURATION`, `mOptsWithFgs`:
  https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/apex/jobscheduler/service/java/com/android/server/alarm/AlarmManagerService.java
- `packages/modules/Permission/PermissionController/res/values/strings.xml` — "Allow to keep app
  working" compatibility grant footer:
  https://raw.githubusercontent.com/GrapheneOS/platform_packages_modules_Permission/17/PermissionController/res/values/strings.xml

Third-party code and reports
- Home Assistant Android: PR #6878, PR #6866, issues #5331/#7034, PR #7259, `WebsocketManager.kt`,
  `CheckLocalNetworkPermissionUseCase.kt`, manifest (URLs inline in §4).
- Meshtastic-Android PRs #6767/#6766 and `MeshServiceOrchestrator.kt` (URLs inline in §4).
- Element X Android PR #7164: https://github.com/element-hq/element-x-android/pull/7164
- Flutter issue #184859: https://github.com/flutter/flutter/issues/184859
- Chromium LNP integration: https://github.com/chromium/chromium/commit/7c1ae435e6a73bef1b033e63863f240dc934665b
- GrapheneOS forum: "Nearby devices 'Allow to keep app working' confusion" (compat grant explanation, weak/user-level):
  https://discuss.grapheneos.org/d/36862-nearby-devices-allow-to-keep-app-working-confusion
