package com.example.wiztroller.model

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Unit tests for WizConstants.
 * Verifies that all protocol constants have expected values.
 */
class WizConstantsTest {

    @Test
    fun commandPortIs38899() {
        assertEquals(38899, WizConstants.COMMAND_PORT)
    }

    @Test
    fun heartbeatPortIs38900() {
        assertEquals(38900, WizConstants.HEARTBEAT_PORT)
    }

    @Test
    fun broadcastAddressIs255255255255() {
        assertEquals("255.255.255.255", WizConstants.BROADCAST_ADDRESS)
    }

    @Test
    fun discoveryTimeoutMsIs1500() {
        assertEquals(1500L, WizConstants.DISCOVERY_TIMEOUT_MS)
    }

    @Test
    fun commandTimeoutMsIs1000() {
        assertEquals(1000L, WizConstants.COMMAND_TIMEOUT_MS)
    }

    @Test
    fun scanTimeoutMsIs300() {
        assertEquals(300L, WizConstants.SCAN_TIMEOUT_MS)
    }

    @Test
    fun maxRetriesIs2() {
        assertEquals(2, WizConstants.MAX_RETRIES)
    }

    @Test
    fun retryDelayMsIs200() {
        assertEquals(200L, WizConstants.RETRY_DELAY_MS)
    }

    @Test
    fun minDimmingIs10() {
        assertEquals(10, WizConstants.MIN_DIMMING)
    }

    @Test
    fun maxDimmingIs100() {
        assertEquals(100, WizConstants.MAX_DIMMING)
    }

    @Test
    fun minTempIs2200() {
        assertEquals(2200, WizConstants.MIN_TEMP)
    }

    @Test
    fun maxTempIs6500() {
        assertEquals(6500, WizConstants.MAX_TEMP)
    }

    @Test
    fun sliderThrottleMsIs100() {
        assertEquals(100L, WizConstants.SLIDER_THROTTLE_MS)
    }
}
