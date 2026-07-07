package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.util.CommonErrorHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Owns broadcast/subnet bulb discovery ([discoverBulbs], [discoverByMac]) — extracted out of
 * [BulbRepository], which still exposes these as its own public methods (thin delegation).
 *
 * Takes the repository's bulb list/mutex/scanning-flag directly (rather than duplicating state)
 * plus callbacks for persistence and post-discovery refresh, so discovery still flows through the
 * SAME source of truth the repository's `bulbs` StateFlow derives from.
 */
class DiscoveryCoordinator(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val isScanning: MutableStateFlow<Boolean>,
    private val protocolCore: BulbousProtocolCore,
    private val discovery: WizDiscovery,
    private val saveAllBulbs: suspend (List<WizBulb>) -> Result<Unit>,
    private val refreshBulb: suspend (String) -> Result<Unit>
) {
    suspend fun discoverBulbs(forceRefresh: Boolean = false): Result<List<WizBulb>> {
        isScanning.value = true
        val result = try {
            protocolCore.resetRateLimiter()
            val discoveredResult = discovery.discover()
            if (discoveredResult.isFailure) {
                discoveredResult
            } else {
                mutex.withLock {
                    val discoveredBulbs = discoveredResult.getOrThrow()
                    if (forceRefresh) bulbs.value = emptyList()

                    discoveredBulbs.forEach { bulb ->
                        val onlineBulb = bulb.copy(isOnline = true)
                        if (bulbs.value.none { it.mac == bulb.mac }) {
                            bulbs.update { it + onlineBulb }
                        } else {
                            // Bulb already known: update state and mark as online, preserving capabilities
                            bulbs.update { list ->
                                list.map { existing ->
                                    if (existing.mac == bulb.mac) {
                                        onlineBulb.copy(
                                            alias = existing.alias,
                                            homeId = existing.homeId,
                                            iconType = existing.iconType,
                                            hasRgb = onlineBulb.hasRgb ?: existing.hasRgb,
                                            hasTemp = onlineBulb.hasTemp ?: existing.hasTemp,
                                            cctRange = onlineBulb.cctRange ?: existing.cctRange,
                                            moduleName = onlineBulb.moduleName ?: existing.moduleName
                                        )
                                    } else existing
                                }
                            }
                        }
                    }

                    // Persist bulbs found during discovery
                    saveAllBulbs(bulbs.value)

                    Result.success(bulbs.value)
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("DiscoveryCoordinator", "discoverBulbs", e))
        } finally {
            isScanning.value = false
        }

        if (result.isSuccess) {
            // Discovery already parsed full getPilot state for every found bulb; the only
            // reason to refresh right after is fetching still-unknown capability data
            // (moduleName). Cap the fan-out so many bulbs don't open unbounded sockets.
            val needingCapabilities = result.getOrThrow().filter { !it.isGroup && it.moduleName == null }
            if (needingCapabilities.isNotEmpty()) {
                supervisorScope {
                    val semaphore = Semaphore(WizConstants.SUBNET_SCAN_CONCURRENCY)
                    needingCapabilities.forEach { bulb ->
                        launch { semaphore.withPermit { refreshBulb(bulb.mac) } }
                    }
                }
            }
        }
        return result
    }

    // No mutex here: the discovery broadcast is network I/O (never lock around it), and the
    // addBulb callback acquires the repository mutex itself — locking here would deadlock on
    // the non-reentrant Mutex the moment a bulb is found.
    suspend fun discoverByMac(mac: String, addBulb: suspend (WizBulb) -> Result<Unit>): Result<WizBulb> {
        protocolCore.resetRateLimiter()
        val result = discovery.discoverByMac(mac)
        if (result.isSuccess) addBulb(result.getOrThrow())
        return result
    }

    /**
     * Refresh a bulb by its IP address.
     * Useful for manual adding where only the IP is known initially.
     */
    suspend fun refreshBulbByIp(ip: String): Result<WizBulb> {
        return try {
            protocolCore.resetRateLimiter()
            val pilotResult = protocolCore.getPilot(ip)
            if (pilotResult.isFailure) return Result.failure(pilotResult.exceptionOrNull()!!)

            val response = pilotResult.getOrThrow()
            val mac = response.result?.get("mac")?.jsonPrimitive?.contentOrNull
                ?: return Result.failure(WizError.ProtocolError("Bulb at $ip responded but MAC is missing"))

            protocolCore.refreshBulb(ip, mac)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("DiscoveryCoordinator", "refreshBulbByIp", e))
        }
    }
}
