package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.getLocalIpAddresses
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the single-bulb refresh path (direct protocol query, falling back to broadcast discovery
 * if the bulb's last-known IP no longer responds) — extracted out of [BulbRepository.refreshBulb],
 * which still exposes the public method (thin delegation for the physical-bulb case; the
 * room-fanout case stays on the repository since it recurses back into `refreshBulb` itself).
 *
 * Takes the repository's bulb list/mutex directly (rather than duplicating state) plus callbacks
 * for the shared "mutate one bulb by mac" primitive and persistence, so a refresh still flows
 * through the SAME source of truth the repository's `bulbs` StateFlow derives from.
 *
 * A failed read only marks the bulb offline when it is evidence about the bulb — see
 * [BulbReachability]. A read the app itself could not perform (blocked send, wrong network)
 * leaves the last known state alone, because the offline notice (#26) reads that state as "this
 * bulb needs attention".
 */
class BulbRefresher(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val protocolCore: BulbousProtocolCore,
    private val saveAllBulbs: suspend (List<WizBulb>) -> Result<Unit>,
    private val updateBulbInternal: suspend (String, (WizBulb) -> WizBulb) -> Result<Unit>,
    /** This phone's own LAN addresses — see [BulbReachability]; injectable for tests. */
    private val localAddresses: () -> List<String> = ::getLocalIpAddresses
) {
    private val logger = AppLogger("BulbRefresher")

    suspend fun refreshBulb(mac: String): Result<Unit> {
        return try {
            val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

            // Capabilities (moduleName, colour channels, Kelvin window) are static; they are only
            // queried while the bulb has not reported them — a missing range is what leaves the
            // temperature slider on the protocol's full window instead of the bulb's own.
            // shortcut: a bulb that reports no range at all is re-asked every refresh; cap it once
            // a real firmware that both omits the range and answers the config queries shows up.
            var result = protocolCore.refreshBulb(
                oldBulb.ip,
                oldBulb.mac,
                fetchCapabilities = oldBulb.moduleName == null || oldBulb.cctRange == null
            )

            // If direct refresh fails, try broadcast discovery as fallback — but only when the
            // failure is evidence about the bulb: a block the app caused cannot be fixed by
            // asking louder, and the broadcast fallback costs a ten-second discovery window on
            // every cycle it runs in.
            var evidence = false
            if (result.isFailure) {
                val failure = result.exceptionOrNull()
                evidence = BulbReachability.isOutageEvidence(oldBulb.ip, failure, localAddresses())
                logger.w("BulbRefresher", "Direct refresh failed for $mac at ${oldBulb.ip}: ${failure?.message}")
                if (evidence) {
                    val discoveryResult = protocolCore.discoverByMac(mac)
                    if (discoveryResult.isSuccess) {
                        val discoveredBulb = discoveryResult.getOrThrow()
                        logger.i("BulbRefresher", "Found bulb $mac via discovery fallback at ${discoveredBulb.ip}")
                        result = Result.success(discoveredBulb)
                    } else {
                        logger.w("BulbRefresher", "Discovery fallback also failed for $mac: ${discoveryResult.exceptionOrNull()?.message}")
                    }
                } else {
                    logger.i("BulbRefresher", "Not judging $mac's reachability: the read never reached this bulb's network")
                }
            }

            if (result.isSuccess) {
                val refreshedBulb = result.getOrThrow()
                logger.d("BulbRefresher", "Successfully refreshed bulb $mac | State: ${refreshedBulb.state}")
                // User-owned fields (alias/home/icon/visibility) and known capabilities survive
                // the read; see the shared merge definition.
                val finalBulb = oldBulb.refreshedFrom(refreshedBulb)
                // Skip the update entirely when nothing changed: no StateFlow emission means
                // no debounced persistence write on quiet periodic-refresh cycles.
                if (finalBulb != oldBulb) {
                    mutex.withLock {
                        updateBulbInternal(mac) { finalBulb }
                        // If IP changed, persist it immediately
                        if (refreshedBulb.ip != oldBulb.ip) {
                            saveAllBulbs(bulbs.value)
                        }
                    }
                }
            } else if (oldBulb.isOnline && evidence) {
                // The bulb was asked, on its own network, and answered nothing: it is offline.
                // (Skip if already offline — no churn.)
                mutex.withLock { updateBulbInternal(mac) { it.copy(isOnline = false) } }
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // An unexpected throw is not an outage either: the bulb was never judged, so its last
            // known state stands. The caller still sees the failure.
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRefresher", "refreshBulb", e))
        }
    }
}
