package com.rtapps.bulbous.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The two decisions of #38, tested at their seams because neither the screen nor the alarm registry
 * may hold a second copy: when the card belongs on screen, and which arming call a fire gets.
 */
class ExactAlarmTest {

    @Test
    fun `card is visible while Schedules exist and the grant is missing`() {
        assertTrue(
            exactAlarmCardVisible(
                supportsSchedules = true,
                allowed = false,
                schedulesPresent = true
            )
        )
    }

    @Test
    fun `card disappears as soon as the grant is held`() {
        assertFalse(
            exactAlarmCardVisible(
                supportsSchedules = true,
                allowed = true,
                schedulesPresent = true
            )
        )
    }

    @Test
    fun `no card before a Schedule exists to run exactly`() {
        assertFalse(
            exactAlarmCardVisible(
                supportsSchedules = true,
                allowed = false,
                schedulesPresent = false
            )
        )
    }

    @Test
    fun `no card on a platform without Schedules`() {
        // Desktop (ADR-0002): the surface does not exist, so neither does its caveat — whatever the
        // grant and schedule state happen to be.
        for (allowed in listOf(true, false)) {
            for (schedulesPresent in listOf(true, false)) {
                assertFalse(
                    exactAlarmCardVisible(
                        supportsSchedules = false,
                        allowed = allowed,
                        schedulesPresent = schedulesPresent
                    ),
                    "desktop must show no exact-alarm card (allowed=$allowed, schedules=$schedulesPresent)"
                )
            }
        }
    }

    @Test
    fun `a fire is armed exactly when the platform allows it`() {
        assertEquals(AlarmArming.EXACT, alarmArming(exactAllowed = true))
    }

    @Test
    fun `a fire is still armed when the grant is missing`() {
        // The fallback is not "do not arm": a run without the grant happens, later, exactly as it did
        // before this ticket — never a lost fire (#38).
        assertEquals(AlarmArming.INEXACT, alarmArming(exactAllowed = false))
    }
}
