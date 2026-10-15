package com.rtapps.bulbous.util

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The Programaciones exemption card's visibility rule, tested at its seam because the screen must
 * not hold a second copy of it (issue #34): the card belongs only where the promise is both possible
 * and not yet protected.
 */
class BatteryExemptionTest {

    @Test
    fun `card is visible while Schedules exist and the app is not exempt`() {
        assertTrue(
            batteryExemptionCardVisible(
                supportsSchedules = true,
                exempt = false,
                schedulesPresent = true
            )
        )
    }

    @Test
    fun `card disappears as soon as the app is exempt`() {
        assertFalse(
            batteryExemptionCardVisible(
                supportsSchedules = true,
                exempt = true,
                schedulesPresent = true
            )
        )
    }

    @Test
    fun `no card before a Schedule exists to protect`() {
        assertFalse(
            batteryExemptionCardVisible(
                supportsSchedules = true,
                exempt = false,
                schedulesPresent = false
            )
        )
    }

    @Test
    fun `no card on a platform without Schedules`() {
        // Desktop (ADR-0002): the surface does not exist, so neither does its caveat — whatever the
        // exemption and schedule state happen to be.
        for (exempt in listOf(true, false)) {
            for (schedulesPresent in listOf(true, false)) {
                assertFalse(
                    batteryExemptionCardVisible(
                        supportsSchedules = false,
                        exempt = exempt,
                        schedulesPresent = schedulesPresent
                    ),
                    "desktop must show no exemption card (exempt=$exempt, schedules=$schedulesPresent)"
                )
            }
        }
    }
}
