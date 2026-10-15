package com.rtapps.bulbous.viewmodel

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.getLocalIpAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import bulbous.composeapp.generated.resources.*

/**
 * Owns discovery start/stop, setup-flow discovery state (`discoveryLogs`, `currentScanningIp`,
 * `discoveredSetupBulbs`), and onboarding-completion — extracted out of [BulbViewModel], which
 * still exposes the SAME public StateFlows/methods (thin delegation) so screens
 * (OnboardingScreen/ScanningScreen/ManageScreen) keep calling `viewModel.discover()`,
 * `viewModel.discoveryLogs`, etc. unchanged.
 *
 * Takes the owning ViewModel's [scope] (so launched work is cancelled with the ViewModel) plus
 * callbacks for cross-cutting concerns that still live on the ViewModel ([onError] for
 * `_lastError`, [onBulbRemoved] for clearing `_selectedBulbMac`) rather than duplicating that
 * state here.
 */
class DiscoveryController(
    private val repository: BulbRepository,
    private val bulbs: StateFlow<List<WizBulb>>,
    private val scope: CoroutineScope,
    private val onError: (WizError?) -> Unit,
    private val onBulbRemoved: (String) -> Unit
) {
    private val log = AppLogger("DiscoveryController", false)

    /** The factory [framedError] builds a discovery failure with (its default is a bulb failure). */
    private val asDiscoveryError: (String, Throwable?) -> WizError = { m, c -> WizError.DiscoveryError(m, c) }

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveryLogs = MutableStateFlow<List<String>>(emptyList())
    val discoveryLogs: StateFlow<List<String>> = _discoveryLogs.asStateFlow()

    private val _currentScanningIp = MutableStateFlow<String?>(null)
    val currentScanningIp: StateFlow<String?> = _currentScanningIp.asStateFlow()

    private val _discoveredSetupBulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    val discoveredSetupBulbs: StateFlow<List<WizBulb>> = _discoveredSetupBulbs.asStateFlow()

    /**
     * Runs [block] with [isDiscovering] flipped on for its duration. Used by
     * [BulbViewModel.toggleAll] to reuse the same "busy" indicator discovery shows, preserving
     * the pre-extraction behavior where a global toggle-all also toggled `_isDiscovering`.
     */
    suspend fun <T> withDiscoveringFlag(block: suspend () -> T): T {
        _isDiscovering.value = true
        try {
            return block()
        } finally {
            _isDiscovering.value = false
        }
    }

    /**
     * A failure coming back from the repository carries the repository/protocol layer's own
     * (English) text, so it is logged and replaced by the localized reason for its kind — the
     * same contract [BulbViewModel.controlError] uses. Passing the raw `WizError` through put
     * English text straight into the error banner (e.g. the add-by-IP duplicate-MAC message).
     */
    private suspend fun framedError(
        cause: Throwable?,
        errorRes: StringResource,
        factory: (String, Throwable?) -> WizError = { message, cause -> WizError.BulbError(message, cause) }
    ): WizError {
        log.e("DiscoveryController", "Discovery action failed", null, cause)
        return factory(framedFailureText(errorRes, cause), cause)
    }

    fun discover() {
        if (_isDiscovering.value) return
        scope.launch {
            _isDiscovering.value = true
            onError(null)
            try {
                val result = repository.discoverBulbs()
                if (result.isFailure) {
                    onError(framedError(result.exceptionOrNull(), Res.string.discovery_failed, asDiscoveryError))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(framedError(e, Res.string.discovery_failed, asDiscoveryError))
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /**
     * Fresh discovery for setup screen.
     * Populates discoveredSetupBulbs without automatically adding to main list.
     */
    fun setupDiscovery() {
        if (_isDiscovering.value) return
        scope.launch {
            _isDiscovering.value = true
            onError(null)
            _discoveredSetupBulbs.value = emptyList()
            try {
                log.i("DiscoveryController", "Starting setup discovery")
                val result = repository.protocolCore.discover()
                if (result.isSuccess) {
                    val found = result.getOrThrow()
                    // Filter out bulbs already in the main list
                    val currentMacs = bulbs.value.map { it.mac }.toSet()
                    _discoveredSetupBulbs.value = found.filter { it.mac !in currentMacs }
                } else {
                    onError(framedError(result.exceptionOrNull(), Res.string.error_setup_discovery_failed, asDiscoveryError))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(framedError(e, Res.string.error_setup_discovery_failed, asDiscoveryError))
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /**
     * Manually add a discovered bulb to the main list.
     */
    fun addBulbToMain(bulb: WizBulb) {
        scope.launch {
            try {
                val result = repository.addBulb(bulb)
                if (result.isSuccess) {
                    repository.saveBulbs()
                    // Remove from discovered list
                    _discoveredSetupBulbs.update { it.filter { b -> b.mac != bulb.mac } }
                } else {
                    onError(framedError(result.exceptionOrNull(), Res.string.error_add_bulb_failed))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(framedError(e, Res.string.error_add_bulb_failed))
            }
        }
    }

    /**
     * Manually remove a bulb from the main list.
     */
    fun removeBulbFromMain(mac: String) {
        scope.launch {
            try {
                val result = repository.removeBulb(mac)
                if (result.isSuccess) {
                    repository.saveBulbs()
                    onBulbRemoved(mac)
                } else {
                    onError(framedError(result.exceptionOrNull(), Res.string.error_remove_bulb_failed))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(framedError(e, Res.string.error_remove_bulb_failed))
            }
        }
    }

    /**
     * Add a bulb by its IP address manually.
     */
    fun addBulbByIp(ip: String) {
        if (ip.isBlank() || _isDiscovering.value) return
        scope.launch {
            _isDiscovering.value = true
            onError(null)
            try {
                val result = repository.refreshBulbByIp(ip)
                if (result.isSuccess) {
                    addBulbToMain(result.getOrThrow())
                } else {
                    onError(framedError(result.exceptionOrNull(), Res.string.error_add_bulb_ip_failed))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(framedError(e, Res.string.error_add_bulb_ip_failed))
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /**
     * Start a deep scan of the local subnet with progress reporting.
     */
    fun startDeepScan() {
        if (_isDiscovering.value) return
        scope.launch {
            _isDiscovering.value = true
            onError(null)
            _discoveryLogs.value = listOf(getString(Res.string.deep_scan_starting))
            _discoveredSetupBulbs.value = emptyList()

            try {
                val localIp = getLocalIpAddress() ?: WizConstants.DEFAULT_LOCAL_IP
                val subnet = localIp.substringBeforeLast(".")
                _discoveryLogs.update { it + "Subnet detected: $subnet.x" }

                val discovery = repository.protocolCore as? WizDiscovery
                if (discovery != null) {
                    val found = discovery.scanSubnet(subnet) { ip, bulb ->
                        _currentScanningIp.value = ip
                        if (bulb != null) {
                            _discoveryLogs.update { it + "Found bulb: ${bulb.mac} at $ip" }
                            _discoveredSetupBulbs.update { current ->
                                if (current.none { it.mac == bulb.mac }) current + bulb else current
                            }
                        }
                    }
                    _discoveryLogs.update { it + "Scan completed. Found ${found.size} bulbs." }
                } else {
                    _discoveryLogs.update { it + "Error: Discovery interface not available" }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _discoveryLogs.update { it + "Error during scan: ${e.message}" }
                onError(framedError(e, Res.string.error_deep_scan_failed, asDiscoveryError))
            } finally {
                _isDiscovering.value = false
                _currentScanningIp.value = null
            }
        }
    }

    /**
     * Mark onboarding as completed in settings.
     */
    fun completeOnboarding() {
        scope.launch {
            try {
                // Add all discovered setup bulbs to the main repository using addOrUpdateBulb
                // This preserves any existing user settings (alias, iconType, etc.)
                _discoveredSetupBulbs.value.forEach { bulb ->
                    repository.addOrUpdateBulb(bulb)
                }
                repository.saveBulbs()

                repository.updateSettings {
                    it.copy(isOnboardingCompleted = true, isInOnboarding = false)
                }

                // Clear the setup discovery list
                _discoveredSetupBulbs.value = emptyList()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("DiscoveryController", "Failed to complete onboarding", null, e)
            }
        }
    }

    /**
     * Rename a bulb in the setup discovery list before saving it to the repository.
     */
    fun renameSetupBulb(mac: String, newName: String, iconType: BulbIconType) {
        _discoveredSetupBulbs.update { current ->
            current.map {
                if (it.mac == mac) {
                    it.copy(alias = newName, iconType = iconType)
                } else {
                    it
                }
            }
        }
    }
}
