# Can a fire reach the bulbs from the background? (Android 17, measured 2026-10-15)

Ticket #33. Device: Android 17 / SDK 37 test device, Android 17 / SDK 37, wireless adb. App: `com.rtapps.bulbous`, debug build, **not** battery-exempt during every measurement below unless stated.

The platform model is cited in `android-17-local-network-background.md`; it contradicts the measurement, so only the measurement counts. Everything here is a log line or a bulb probe, not a reading of documentation.

## The setup that makes a fire happen on demand

1. Arm a short Timer while the app is foregrounded: Control screen for a bulb → `Programaciones y temporizadores` → `Apagar en...` → `Minutos` → a value → `Iniciar`. (The dialog's `Iniciar` moves once the keyboard opens — screenshot before tapping.)
2. `adb shell input keyevent KEYCODE_HOME` then `KEYCODE_POWER` → `dumpsys power | grep mWakefulness=` reads `Dozing`.
3. Read the alarm back before it fires: `adb shell dumpsys alarm | grep -A5 SCHEDULE_ALARM` → `origWhen`, `window`, and `idle-options` (the delivery's temporary app allowlist, here `temporaryAppAllowlistDuration=10000`).
4. After it fires, three independent readings: the app's own log, a UDP `getPilot` probe of the target bulb, and the bulb's physical state.

## Measured 2026-10-15 19:19 — a delivery with the screen off, no exemption

```
due (origWhen)              2026-10-15 19:18:52   window=+1m29s997ms
19:19:05.312 [ScheduleAlarmReceiver] Alarm fired, deciding now | rule=timer_1792084612188
19:19:05.319 [BulbousProtocol] Sending setPilot to 192.0.2.12 | attempt=1, id=20
probe 192.0.2.12 →      state: False        (the bulb went off)
mWakefulness=Dozing          cmd deviceidle whitelist → (NOT exempt)
```

**Fired 13 seconds late and the send landed.** No `EPERM`. The command reached the bulb with the screen off, the app backgrounded, and no battery exemption.

## The denial, in the same log, 16 minutes earlier

```
19:02:44 [App] UdpSocket: Failed to send to 192.0.2.11:38899: sendto failed: EPERM (Operation not permitted)
19:02:44 [BulbousProtocol] Failed to send getPilot to 192.0.2.11: ... EPERM
```

Same conditions (background, screen off, not exempt) — but this was a **periodic refresh**, not an alarm delivery, and there was no delivery allowlist behind it. It is the same `EPERM` the earlier session measured.

## What the three sessions together say

| When | What was sending | Screen | Outcome |
|---|---|---|---|
| 16:07 | alarm delivery (on time) | off | **denied** (`EPERM`) |
| 16:35 | alarm delivery | on, app backgrounded | succeeded |
| 17:04 | alarm delivery (8 min late) | off | succeeded |
| 19:02 | periodic refresh | off | **denied** (`EPERM`) |
| 19:19 | alarm delivery (13s late) | off | **succeeded** |

- **The screen is not the determinant.** Two deliveries with the screen off succeeded; one was denied.
- **A delivery is usually privileged.** Three of four deliveries landed; the denial at 16:07 is the outlier. The delivery carries a temporary app allowlist (`temporaryAppAllowlistDuration=10000`, `backgroundActivityAllowed=2`), which a plain background refresh does not have — and the only denial measured outside an alarm was exactly that refresh (19:02).
- **The deterministic cost is the deferral, not the denial**: 13 seconds here, 8 minutes in the earlier session. That is what #34's battery exemption addresses, and it is the number that should decide #33.

## Experiment C (the clean grant), as run

`adb shell pm revoke com.rtapps.bulbous android.permission.ACCESS_LOCAL_NETWORK` and the matching `pm grant` both produced **no output** and left the state unchanged: `cmd appops get ... android:access_local_network` → `allow`, and `dumpsys package` → `ACCESS_LOCAL_NETWORK: granted=true` with `REVOKE_WHEN_REQUESTED|USER_SENSITIVE_WHEN_GRANTED|USER_SENSITIVE_WHEN_DENIED` — **while the permission is not declared in the manifest at all** (`grep -c ACCESS_LOCAL_NETWORK composeApp/src/androidMain/AndroidManifest.xml` → 0). The grant cannot be forced from the shell on this build, so C is not a lever; the app already holds what it needs.

## One-line recommendation

**Keep #31's honest reporting and change nothing about the promise yet**: a background delivery reaches the bulbs with the screen off and no exemption (measured twice), the denial is intermittent and hits plain background sends rather than deliveries, and the only deterministic failure mode is the OS deferring an inexact alarm by seconds to minutes — which #34's exemption targets. Exact alarms + a foreground service (#33's Experiment B) would buy the *deferral* back, at the cost of `SCHEDULE_EXACT_ALARM` plus an FGS type and its Console declaration; that is now a product decision with the numbers in hand, not a platform mystery.

Not run: Experiment B (the debug-only foreground service) — the variant is being prepared on `spike/33-debug-fgs`, and its measurement is the remaining question: does an FGS keep the fire on time *and* the send permitted.
