package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.physical
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

/** How long a Bulb may stay unreachable before it earns the offline notice (10 minutes, story 16). */
const val OFFLINE_NOTICE_DELAY_MILLIS = 10 * 60_000L

/**
 * The second of the app's two notices (#26): a Bulb that was reachable and then stayed unreachable
 * for [thresholdMillis] emits once. Deliberately free of Android — it is fed the repository's own
 * `bulbs` stream, so the "once per outage, never for a Bulb never seen" rule is testable without a
 * device, and the adapter only posts what comes out of [notices].
 *
 * The rule in full:
 * - a Bulb that was online at least once in this process and then stops answering is watched;
 * - exactly [thresholdMillis] later, still offline, it emits once — one fact ("this Bulb needs
 *   attention") rather than a ticker per refresh (story 17);
 * - a Bulb that comes back and drops again emits again: that is a new outage;
 * - a Bulb nobody has seen online — never discovered, or discovered after it was already dark —
 *   never emits. Its last known state was never "reachable", so there is no outage to report;
 * - Rooms and hidden Bulbs never emit: a Room is an aggregate that owns no hardware, and a hidden
 *   Bulb is one the user asked not to hear about (story 13).
 */
class OfflineWatch(
    private val bulbs: Flow<List<WizBulb>>,
    private val thresholdMillis: Long = OFFLINE_NOTICE_DELAY_MILLIS
) {
    /** Emits each Bulb that has just crossed the unreachable threshold — see the class doc. */
    fun notices(): Flow<WizBulb> = channelFlow {
        // [watching] holds each Bulb's pending timer, [reported] keeps one notice per outage and is
        // cleared as soon as the Bulb answers again; [seenOnline] is what "reachable" means and
        // outlives the outage.
        val seenOnline = mutableSetOf<String>()
        val watching = mutableMapOf<String, Job>()
        val reported = mutableSetOf<String>()

        bulbs.collect { entities ->
            for (bulb in entities.physical()) {
                if (bulb.isHidden) continue
                val mac = bulb.mac
                if (bulb.isOnline) {
                    watching.remove(mac)?.cancel()
                    reported.remove(mac)
                    seenOnline.add(mac)
                    continue
                }
                if (mac !in seenOnline || mac in reported || mac in watching) continue
                watching[mac] = launch {
                    delay(thresholdMillis)
                    // Both mutations happen before the (suspending) emit, so this job only ever
                    // removes and reports its own watch.
                    watching.remove(mac)
                    if (reported.add(mac)) send(bulb)
                }
            }
        }
    }
}
