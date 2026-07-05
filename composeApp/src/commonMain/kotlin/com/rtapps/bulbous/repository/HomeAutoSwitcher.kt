package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.network.WifiManager
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the Wi-Fi BSSID/SSID home auto-switch polling loop that used to live inline in
 * [BulbRepository]'s `init {}` block. Extracted so the loop's lifecycle (start/stop) and its
 * failure-backoff policy can be reasoned about — and tested — independently of the repository.
 *
 * Polls every [BASE_INTERVAL_MS] while [settingsProvider] reports `autoSwitchHome == true`. On
 * a match against the current Wi-Fi BSSID/SSID that differs from the active home, invokes
 * [onHomeMatched] with the matched home's id.
 *
 * Consecutive detection-loop failures back off exponentially (doubling, capped at
 * [MAX_INTERVAL_MS]) so a persistently failing Wi-Fi query doesn't spin a tight loop; any
 * successful iteration resets the interval back to [BASE_INTERVAL_MS].
 *
 * [getCurrentBssid]/[getCurrentSsid] are plain lambdas (rather than a concrete [WifiManager]
 * reference) specifically so tests can inject a fake Wi-Fi state without needing a
 * platform-specific `expect/actual` fake — see the secondary constructor below for the
 * production wiring.
 */
class HomeAutoSwitcher(
    private val getCurrentBssid: () -> String?,
    private val getCurrentSsid: () -> String?,
    private val settingsProvider: () -> AppSettings,
    private val onHomeMatched: suspend (homeId: String) -> Unit,
    private val scope: CoroutineScope
) {
    constructor(
        wifiManager: WifiManager,
        settingsProvider: () -> AppSettings,
        onHomeMatched: suspend (homeId: String) -> Unit,
        scope: CoroutineScope
    ) : this(
        getCurrentBssid = { wifiManager.getCurrentBSSID() },
        getCurrentSsid = { wifiManager.getCurrentSSID() },
        settingsProvider = settingsProvider,
        onHomeMatched = onHomeMatched,
        scope = scope
    )

    private val logger = AppLogger("HomeAutoSwitcher")
    private var job: Job? = null

    /** Starts the polling loop. No-op if already running. */
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            var currentIntervalMs = BASE_INTERVAL_MS
            while (isActive) {
                var iterationFailed = false
                try {
                    val settings = settingsProvider()
                    if (settings.autoSwitchHome) {
                        val currentBssid = getCurrentBssid()
                        val currentSsid = getCurrentSsid()

                        if (currentBssid != null || currentSsid != null) {
                            val matchedHome = settings.homes.find { home ->
                                val bssidMatch = currentBssid != null && home.bssid?.equals(currentBssid, ignoreCase = true) == true
                                val ssidMatch = currentSsid != null && home.ssid?.equals(currentSsid, ignoreCase = true) == true
                                bssidMatch || ssidMatch
                            }

                            if (matchedHome != null && matchedHome.id != settings.activeHomeId) {
                                logger.i(
                                    "HomeDetection",
                                    "Auto-switching home to ${matchedHome.name} based on Wi-Fi (BSSID: $currentBssid, SSID: $currentSsid)"
                                )
                                onHomeMatched(matchedHome.id)
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    iterationFailed = true
                    logger.w("HomeDetection", "Detection loop error", context = mapOf("error" to (e.message ?: "Unknown")))
                }

                currentIntervalMs = if (iterationFailed) {
                    (currentIntervalMs * 2).coerceAtMost(MAX_INTERVAL_MS)
                } else {
                    BASE_INTERVAL_MS
                }
                delay(currentIntervalMs)
            }
        }
    }

    /** Stops the polling loop. Safe to call even if not started. */
    fun stop() {
        job?.cancel()
        job = null
    }

    companion object {
        /** Base poll interval: check Wi-Fi state every 20 seconds. */
        const val BASE_INTERVAL_MS = 20_000L

        /** Cap for exponential backoff after consecutive failures: 5 minutes. */
        const val MAX_INTERVAL_MS = 300_000L
    }
}
