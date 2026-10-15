package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.CommonErrorHandler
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
 */
class BulbRefresher(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val protocolCore: BulbousProtocolCore,
    private val saveAllBulbs: suspend (List<WizBulb>) -> Result<Unit>,
    private val updateBulbInternal: suspend (String, (WizBulb) -> WizBulb) -> Result<Unit>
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

            // If direct refresh fails, try broadcast discovery as fallback
            if (result.isFailure) {
                logger.w("BulbRefresher", "Direct refresh failed for $mac at ${oldBulb.ip}: ${result.exceptionOrNull()?.message}")
                val discoveryResult = protocolCore.discoverByMac(mac)
                if (discoveryResult.isSuccess) {
                    val discoveredBulb = discoveryResult.getOrThrow()
                    logger.i("BulbRefresher", "Found bulb $mac via discovery fallback at ${discoveredBulb.ip}")
                    result = Result.success(discoveredBulb)
                } else {
                    logger.w("BulbRefresher", "Discovery fallback also failed for $mac: ${discoveryResult.exceptionOrNull()?.message}")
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
            } else {
                // Network failure: mark bulb as offline (skip if already offline — no churn)
                if (oldBulb.isOnline) {
                    mutex.withLock { updateBulbInternal(mac) { it.copy(isOnline = false) } }
                }
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Network exception: best-effort offline mark — the refresh failure below is what the
            // caller sees, but a mark that fails on its own must not disappear silently.
            try {
                mutex.withLock { updateBulbInternal(mac) { it.copy(isOnline = false) } }
            } catch (markFailure: Exception) {
                if (markFailure is kotlinx.coroutines.CancellationException) throw markFailure
                logger.w("BulbRefresher", "Could not mark $mac offline: ${markFailure.message}")
            }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRefresher", "refreshBulb", e))
        }
    }
}
