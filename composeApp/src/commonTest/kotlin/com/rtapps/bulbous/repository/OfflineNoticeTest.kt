package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The offline notice (#26) end to end at its real seam: the repository decides a Bulb is offline,
 * [OfflineWatch] turns that into one notice, and the Android engine posts it.
 *
 * The reported bug lived here: after ten minutes in the background every Bulb was reported as
 * unreachable, because a refresh the app itself could not perform (Android 17 refuses a background
 * local-network send with `EPERM`) was read as the Bulb being down. Unknown is not offline.
 *
 * The watch's threshold is shortened to virtual seconds here; [OfflineWatchTest] owns the
 * ten-minute constant itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineNoticeTest {

    @Test
    fun `bulb that stops answering on this network is noticed`() = runNoticeTest { fixture, notices ->
        fixture.protocol.refreshableByMac[BULB] = onlineBulb()
        fixture.repository.addBulb(onlineBulb())
        runCurrent()
        assertTrue(fixture.repository.bulbs.value.single().isOnline, "the Bulb started out reachable")

        // Powered off: the request goes out, nothing answers it.
        fixture.protocol.refreshableByMac.remove(BULB)
        fixture.protocol.refreshFailure = WizError.NoAnswerError("Command timed out to $IP after 2 attempts")
        fixture.repository.refreshBulb(BULB)
        runCurrent()

        assertFalse(fixture.repository.bulbs.value.single().isOnline, "a missed answer marks the Bulb offline")

        advanceTimeBy(NOTICE_THRESHOLD_MILLIS)
        runCurrent()
        assertEquals(listOf(BULB), notices.map { it.mac })
    }

    @Test
    fun `send the OS refused is not a bulb outage`() = runNoticeTest { fixture, notices ->
        fixture.protocol.refreshableByMac[BULB] = onlineBulb()
        fixture.repository.addBulb(onlineBulb())
        runCurrent()

        // The measured Android 17 background shape: the datagram never left the phone.
        fixture.protocol.refreshableByMac.remove(BULB)
        fixture.protocol.refreshFailure = WizError.NetworkError(
            "Failed to send to $IP:38899: sendto failed: EPERM (Operation not permitted)"
        )
        fixture.repository.refreshBulb(BULB)
        runCurrent()

        assertTrue(
            fixture.repository.bulbs.value.single().isOnline,
            "the phone could not ask, so the Bulb keeps its last known state"
        )

        advanceTimeBy(NOTICE_THRESHOLD_MILLIS * 3)
        runCurrent()
        assertEquals(emptyList(), notices.map { it.mac })
    }

    @Test
    fun `bulb on a network this phone is not on is not judged`() = runNoticeTest(
        // Mobile data (or someone else's Wi-Fi): the home LAN is out of reach, so silence from
        // the bulb says nothing about the bulb.
        localAddresses = listOf("10.0.0.7")
    ) { fixture, notices ->
        fixture.protocol.refreshableByMac[BULB] = onlineBulb()
        fixture.repository.addBulb(onlineBulb())
        runCurrent()

        fixture.protocol.refreshableByMac.remove(BULB)
        fixture.protocol.refreshFailure = WizError.NoAnswerError("Command timed out to $IP after 2 attempts")
        fixture.repository.refreshBulb(BULB)
        runCurrent()

        assertTrue(
            fixture.repository.bulbs.value.single().isOnline,
            "an unreachable network is not an unreachable bulb"
        )

        advanceTimeBy(NOTICE_THRESHOLD_MILLIS * 3)
        runCurrent()
        assertEquals(emptyList(), notices.map { it.mac })
    }

    /** A [TestScope] fixture whose repository judges reachability against [localAddresses]. */
    private fun runNoticeTest(
        localAddresses: List<String> = LOCAL_ADDRESSES,
        block: suspend TestScope.(Fixture, MutableList<WizBulb>) -> Unit
    ) = runTest {
        val protocol = FakeBulbousProtocol()
        val repositoryScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val repository = BulbRepository(
            protocolCore = protocol,
            bulbControl = protocol,
            discovery = protocol,
            persistence = FakeBulbPersistence(),
            repositoryScope = repositoryScope,
            localAddresses = { localAddresses }
        )
        runCurrent()

        // Observe from the start: the notice needs to have seen the Bulb reachable in this process.
        val notices = mutableListOf<WizBulb>()
        backgroundScope.launch {
            OfflineWatch(repository.bulbs, thresholdMillis = NOTICE_THRESHOLD_MILLIS)
                .notices()
                .collect { notices += it }
        }
        runCurrent()

        try {
            block(Fixture(repository, protocol), notices)
        } finally {
            repositoryScope.cancel()
        }
    }

    private class Fixture(
        val repository: BulbRepository,
        val protocol: FakeBulbousProtocol
    )

    private fun onlineBulb() = WizBulb(ip = IP, mac = BULB, state = true, isOnline = true)

    private companion object {
        const val BULB = "AABBCCDDEEFF"
        const val IP = "192.168.1.10"

        /** The phone shares the Bulb's /24 — the normal home-LAN case. */
        val LOCAL_ADDRESSES = listOf("192.168.1.42")

        const val NOTICE_THRESHOLD_MILLIS = 10_000L
    }
}
