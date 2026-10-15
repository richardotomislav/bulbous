# Schedules live in the app, and only on Android

Context: the 2026-10-15 grill settled a scheduling feature. Research against primary sources
established that WiZ bulbs cannot be *given* a schedule over the local protocol: `setSchd`/`setSchdPset`
are MQTT-only (over UDP they answer `-32600 Invalid Request`), no `getSchdPset` exists in any source,
the vendor's own UDP library has no schedule API, and the vendor provisions schedules from the cloud —
after which the bulb runs them from its own memory. A local client can only *re-activate* an existing
rhythm preset (`setPilot {"state":true}` with no mode/brightness). **Decision: Schedules and Timers are
app-side rules that run only while the app can run them, and the feature is Android-only** — desktop
hides it rather than showing a list that cannot fire without a tray-resident service.

Considered options: *bulb-side schedules* — impossible over UDP, and cloud provisioning contradicts the
strict-local, no-account scope settled in the redesign grill; *desktop with a tray-resident scheduler* —
rejected for this build: parity would mean owning a background service's lifecycle on a platform where
the app is closed most of the time; *app-side schedules on both platforms with an honest caveat* —
rejected: a feature that silently does nothing reads as broken, which is the class of complaint the
redesign existed to fix.

Consequences: a Schedule can silently not fire when the phone is off or the app is force-stopped. The
creation UI says so, and a missed run is reported on the next app start — skipped, never caught up.
Windows users get no scheduling until someone builds the tray service. Rhythm is the one scheduling-ish
thing that IS local, and it stays available on both platforms as a re-activation action.

Constraint discovered on hardware (2026-10-15, Galaxy S25, Android 17): a fire that *does* happen while
the device is idle cannot always reach the bulbs. The alarm's temporary allowlist covers power, not
network, so once the screen has been off long enough for the device to idle, the local-network send is
denied (`sendto failed: EPERM`) while the identical send succeeds with the screen on — measured both
ways, same engine, same command. A refused fire is therefore reported exactly like a missed one
(issue #31: one entry, one notice, no retry), and whether an exact alarm plus a short foreground service
can hold network access across a delivery is an open measurement (issue #33) that would need
`SCHEDULE_EXACT_ALARM` and a Play-policy conversation. Until then: **a Schedule is a promise the app
keeps while the phone is awake, and an honest report when it cannot** — never a silent no-op.

Status: accepted (2026-10-15).
