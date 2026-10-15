package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.StateFlow

/**
 * The OS switch that decides whether an inexact alarm is allowed to be held back. The fire
 * measurements on the S25 (issue #34) are why this exists: while the app was battery-optimized, a
 * run due at 16:56 did not fire until 17:04, and a screen-off send came back `EPERM`. Using
 * Schedules at all means promising "off at 23:30", so the ask belongs where that promise is made
 * (`SchedulesScreen`), not in Ajustes.
 *
 * This is only the read of the state plus the two ways to reach the switch. Android implements it
 * (`AndroidBatteryExemption`); the desktop has no such optimization to lift, so its [exempt] is
 * always true.
 */
interface BatteryExemption {
    /** Whether the OS exempts this app from its battery optimizations right now. */
    val exempt: StateFlow<Boolean>

    /**
     * Opens the surface that grants it: the direct system dialog, and the battery-optimization
     * settings screen when the OS cannot resolve the direct one — never a silent no-op.
     */
    fun request()

    /**
     * Re-reads the state. Granting it happens in the system's own surface, which is not our event
     * to observe, so the caller re-checks whenever its screen resumes.
     */
    fun refresh()
}

/** The current platform's battery-optimization exemption — see [BatteryExemption]. */
expect fun batteryExemption(): BatteryExemption

/**
 * Whether Programaciones shows the exemption card. THE rule, kept out of the composable so the
 * screen and the test read the same decision, and it is narrow on purpose: the card is the
 * promise's own caveat, so it is absent wherever the promise is not being made — on a platform
 * without Schedules (desktop, ADR-0002, the same flag that hides the whole surface) and while no
 * Schedule is stored — and absent once the app is exempt, at which point there is nothing to lift.
 */
fun batteryExemptionCardVisible(
    supportsSchedules: Boolean,
    exempt: Boolean,
    schedulesPresent: Boolean
): Boolean = supportsSchedules && !exempt && schedulesPresent
