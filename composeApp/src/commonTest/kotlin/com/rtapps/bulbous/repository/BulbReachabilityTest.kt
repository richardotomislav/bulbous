package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizError
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The reachability gate in isolation ([BulbReachability]): what a failed read is allowed to mean.
 * [OfflineNoticeTest] covers the same rule end to end, through the repository and the notice.
 */
class BulbReachabilityTest {

    @Test
    fun `only an unanswered request is evidence of an outage`() {
        assertTrue(BulbReachability.isEvidenceOfOutage(WizError.NoAnswerError("no answer from $IP")))

        // The request never reached the wire: the bulb was not asked.
        assertFalse(BulbReachability.isEvidenceOfOutage(sendFailure()))
        // The bulb answered something, even if it was unusable.
        assertFalse(BulbReachability.isEvidenceOfOutage(WizError.ProtocolError("invalid response")))
        assertFalse(BulbReachability.isEvidenceOfOutage(WizError.NetworkError("Rate limit exceeded for $IP")))
        assertFalse(BulbReachability.isEvidenceOfOutage(IllegalStateException("unexpected")))
        assertFalse(BulbReachability.isEvidenceOfOutage(null))
    }

    @Test
    fun `a bulb on one of the phone's own networks is on its network`() {
        assertTrue(BulbReachability.isOnLocalNetwork(IP, listOf("192.168.1.42")))
        // Wi-Fi and mobile data up at once: the list carries both, any match counts.
        assertTrue(BulbReachability.isOnLocalNetwork(IP, listOf("10.0.0.7", "192.168.1.42")))
    }

    @Test
    fun `a bulb on another network is not`() {
        // Mobile data only, and a Wi-Fi network with a different LAN.
        assertFalse(BulbReachability.isOnLocalNetwork(IP, listOf("10.0.0.7")))
        assertFalse(BulbReachability.isOnLocalNetwork(IP, listOf("192.168.0.42")))
        // No network at all: nothing can be judged.
        assertFalse(BulbReachability.isOnLocalNetwork(IP, emptyList()))
    }

    @Test
    fun `addresses that are not IPv4 never match`() {
        assertFalse(BulbReachability.isOnLocalNetwork(IP, listOf("fe80::1", "not-an-address", "192.168.1")))
        assertFalse(BulbReachability.isOnLocalNetwork("fe80::1", listOf("192.168.1.42")))
        assertFalse(BulbReachability.isOnLocalNetwork("not-an-address", listOf("192.168.1.42")))
    }

    @Test
    fun `an unanswered request on another network is still not evidence`() {
        val noAnswer = WizError.NoAnswerError("no answer from $IP")
        assertTrue(BulbReachability.isOutageEvidence(IP, noAnswer, listOf("192.168.1.42")))
        assertFalse(BulbReachability.isOutageEvidence(IP, noAnswer, listOf("10.0.0.7")))
        assertFalse(BulbReachability.isOutageEvidence(IP, sendFailure(), listOf("192.168.1.42")))
    }

    private fun sendFailure() = WizError.NetworkError(
        "Failed to send to $IP:38899: sendto failed: EPERM (Operation not permitted)"
    )

    private companion object {
        const val IP = "192.168.1.10"
    }
}
