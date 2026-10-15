package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.StateFlow

/**
 * The OS switch that decides whether a Schedule's alarm may be exact. The fire measurements on the
 * S25 (issue #33) are why this exists: a run due at 19:18:52 fired at 19:19:05 on the inexact arm,
 * and the earlier session measured 8 minutes of deferral — so "off at 23:30" is not the promise
 * unless the alarm is exact. `SCHEDULE_EXACT_ALARM` is granted from a system screen rather than a
 * runtime dialog, so the ask belongs where the promise is made (`SchedulesScreen`), next to #34's
 * battery exemption and read the same way.
 *
 * This is only the read of the state plus the way to reach the screen. Android implements it
 * (`AndroidExactAlarm`); the desktop runs no alarms at all, so it reports allowed and does nothing.
 */
interface ExactAlarm {
    /** Whether this app may arm an exact alarm right now. */
    val allowed: StateFlow<Boolean>

    /**
     * Opens the system screen that grants it, scoped to this package — the only surface that can
     * flip the switch, so it is never a silent no-op.
     */
    fun request()

    /**
     * Re-reads the state. Granting it happens in the system's own screen, which is not our event to
     * observe, so the caller re-checks whenever its screen resumes.
     */
    fun refresh()
}

/** The current platform's exact-alarm state — see [ExactAlarm]. */
expect fun exactAlarm(): ExactAlarm

/**
 * Whether Programaciones shows the exact-alarm card. THE rule, kept out of the composable so the
 * screen and the test read the same decision, and it is as narrow as #34's: the card is the
 * promise's own caveat, so it is absent wherever the promise is not being made — on a platform
 * without Schedules (desktop, ADR-0002) and while no Schedule is stored — and absent once the grant
 * is held, at which point there is nothing to ask for.
 */
fun exactAlarmCardVisible(
    supportsSchedules: Boolean,
    allowed: Boolean,
    schedulesPresent: Boolean
): Boolean = supportsSchedules && !allowed && schedulesPresent

/**
 * How a Schedule's alarm is armed (#38): [EXACT] when the platform allows it, [INEXACT] — the
 * `setAndAllowWhileIdle` arm the app used before, which Doze defers by seconds to minutes — when it
 * does not. Named rather than a Boolean so the arming call site reads as the choice it is.
 */
enum class AlarmArming { EXACT, INEXACT }

/** The arming choice, without an `AlarmManager` in sight: allowed exactly, or not. */
fun alarmArming(exactAllowed: Boolean): AlarmArming =
    if (exactAllowed) AlarmArming.EXACT else AlarmArming.INEXACT
