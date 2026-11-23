package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizError

/**
 * Whether a failed read is evidence about the *bulb* or only about this phone.
 *
 * A reachability failure has two independent causes and only one of them says the bulb is down:
 *
 * - the request has to have reached the wire — a send the OS refused (Android 17 answers `EPERM`
 *   to a background local-network send, measured in #33/#31) or a missing route means the bulb was
 *   never asked;
 * - the phone has to be on the bulb's own network — a bulb on the home LAN cannot be judged while
 *   the phone is on mobile data or on someone else's Wi-Fi, and a bulb in another Home is on a
 *   network this phone is not on at all.
 *
 * Both gates exist because of a reported regression: after ten minutes in the background every
 * bulb was announced as unreachable, because the app read its own inability to ask as an outage.
 * Unknown is not offline — a bulb whose state cannot be judged keeps its last known state.
 */
object BulbReachability {

    /**
     * Whether [failure] is evidence that the bulb answered nothing. Only a request that was put on
     * the wire and went unanswered ([WizError.NoAnswerError]) is: a refused or unparseable answer
     * is still an answer, and a blocked or route-less send never asked the question.
     */
    fun isEvidenceOfOutage(failure: Throwable?): Boolean = failure is WizError.NoAnswerError

    /**
     * Whether [bulbIp] sits on one of [localAddresses]' networks. Addresses are compared on their
     * first three octets — the /24 that a home LAN shares, which is both the widest claim this
     * check can make without platform network masks and exactly the granularity a bulb list needs.
     * IPv6 and malformed addresses never match.
     */
    fun isOnLocalNetwork(bulbIp: String, localAddresses: List<String>): Boolean {
        val bulbNetwork = networkOf(bulbIp) ?: return false
        return localAddresses.any { networkOf(it) == bulbNetwork }
    }

    /** Both gates at once: a failed read counts as an outage only when it could actually ask. */
    fun isOutageEvidence(
        bulbIp: String,
        failure: Throwable?,
        localAddresses: List<String>
    ): Boolean = isEvidenceOfOutage(failure) && isOnLocalNetwork(bulbIp, localAddresses)

    /** The first three octets of an IPv4 address, or null when [address] is not one. */
    private fun networkOf(address: String): String? {
        val octets = address.split('.')
        if (octets.size != 4) return null
        if (octets.any { octet -> octet.isEmpty() || octet.toIntOrNull() !in 0..255 }) return null
        return octets.take(3).joinToString(".")
    }
}
