package com.rtapps.bulbous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.util.getLocalIpAddress
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.BulbousProtocol
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import org.jetbrains.compose.resources.getString
import bulbous.composeapp.generated.resources.*

/**
 * ViewModel for managing bulb state and UI interactions.
 * Throttles slider changes to prevent UDP flooding.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class BulbViewModel(initialRepository: BulbRepository? = null) : ViewModel() {

    private val log = AppLogger("BulbViewModel", false)

    // Current active repository. 
    // Using a MutableStateFlow to allow swapping (needed for Android lifecycle)
    private val _repositoryFlow = MutableStateFlow<BulbRepository>(
        initialRepository ?: BulbRepository(BulbousProtocol())
    )
    
    val repository: BulbRepository get() = _repositoryFlow.value

    // Reactive bulbs list that follows the active repository
    val bulbs: StateFlow<List<WizBulb>> = _repositoryFlow
        .flatMapLatest { it.bulbs }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Filtered bulbs based on active home and visibility
    val homeFilteredBulbs: StateFlow<List<WizBulb>> = combine(bulbs, repository.settings) { list, settings ->
        val activeHomeId = settings.activeHomeId
        list.filter { it.homeId == activeHomeId && !it.isHidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    // Discovery logs and progress
    private val _discoveryLogs = MutableStateFlow<List<String>>(emptyList())
    val discoveryLogs: StateFlow<List<String>> = _discoveryLogs.asStateFlow()

    private val _currentScanningIp = MutableStateFlow<String?>(null)
    val currentScanningIp: StateFlow<String?> = _currentScanningIp.asStateFlow()

    // Discovery for setup (separate from main list)
    private val _discoveredSetupBulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    val discoveredSetupBulbs: StateFlow<List<WizBulb>> = _discoveredSetupBulbs.asStateFlow()

    private val _selectedBulbMac = MutableStateFlow<String?>(null)
    val selectedBulbMac: StateFlow<String?> = _selectedBulbMac.asStateFlow()

    // Reactive selected bulb that follows BOTH Mac changes AND repository/list changes
    val selectedBulb: StateFlow<WizBulb?> = combine(bulbs, _selectedBulbMac) { list, mac ->
        list.find { it.mac == mac }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Rename dialog state
    private val _renamingBulbMac = MutableStateFlow<String?>(null)
    val renamingBulbMac: StateFlow<String?> = _renamingBulbMac.asStateFlow()
    
    // Error handling
    private val _lastError = MutableStateFlow<WizError?>(null)
    val lastError: StateFlow<WizError?> = _lastError.asStateFlow()

    // Post-control refresh: tracks pending refresh jobs per bulb to avoid duplicates
    private val pendingRefreshJobs = mutableMapOf<String, Job>()

    // Throttled brightness updates
    private data class BrightnessUpdate(val mac: String, val dimming: Int)
    private val brightnessFlow = MutableSharedFlow<BrightnessUpdate>(extraBufferCapacity = 64)

    // Throttled temperature updates
    private data class TemperatureUpdate(val mac: String, val temp: Int)
    private val temperatureFlow = MutableSharedFlow<TemperatureUpdate>(extraBufferCapacity = 64)

    // Global control throttle flows
    private data class GlobalBrightnessUpdate(val dimming: Int)
    private val globalBrightnessFlow = MutableSharedFlow<GlobalBrightnessUpdate>(extraBufferCapacity = 64)

    private data class GlobalTempUpdate(val temp: Int)
    private val globalTempFlow = MutableSharedFlow<GlobalTempUpdate>(extraBufferCapacity = 64)

    private val _isAppInForeground = MutableStateFlow(true)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
        log.i("BulbViewModel", "App foreground state changed to: $inForeground")
        if (inForeground) {
            viewModelScope.launch {
                try {
                    repository.refreshAllBulbs()
                    log.i("BulbViewModel", "Triggered immediate refresh on app resume")
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    log.w("BulbViewModel", "Failed to refresh bulbs on resume")
                }
            }
        }
    }

    init {
        // Load persisted bulbs on startup if using own repository
        if (initialRepository == null) {
            viewModelScope.launch {
                try {
                    // Only load if the shared repository is empty
                    if (repository.bulbs.value.isEmpty()) {
                        repository.loadPersistedBulbs()
                        log.i("BulbViewModel", "Loaded persisted bulbs on startup")
                    } else {
                        log.i("BulbViewModel", "Using already populated repository")
                    }

                    // Check if we're in onboarding mode
                    val settings = repository.settings.value
                    
                    // If we have bulbs, ensure they are online. If empty, start discovery.
                    // But only if not in onboarding mode to prevent MAC conflicts
                    val currentBulbs = repository.bulbs.value
                    if (!settings.isInOnboarding) {
                        if (currentBulbs.isEmpty()) {
                            log.i("BulbViewModel", "No bulbs found, starting discovery")
                            discover()
                        } else if (currentBulbs.any { !it.isOnline }) {
                            log.i("BulbViewModel", "Some bulbs are offline, starting discovery refresh")
                            discover()
                        }
                    } else {
                        log.i("BulbViewModel", "Skipping auto-discovery (in onboarding mode)")
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    log.e("BulbViewModel", "Failed to initialize repository", null, e)
                } finally {
                    _isInitializing.value = false
                }
            }
        } else {
            _isInitializing.value = false
        }

        // Debounce brightness slider changes to ~100ms
        viewModelScope.launch {
            brightnessFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    try {
                        val result = repository.setBrightness(update.mac, update.dimming)
                        if (result.isFailure) {
                            _lastError.value = result.exceptionOrNull() as? WizError
                        } else {
                            // Post-control refresh: verify the bulb accepted the change
                            schedulePostControlRefresh(update.mac)
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _lastError.value = WizError.BulbError(getString(Res.string.error_brightness_update, e.message ?: ""), e)
                    }
                }
        }

        // Debounce temperature slider changes
        viewModelScope.launch {
            temperatureFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    try {
                        val result = repository.setTemperature(update.mac, update.temp)
                        if (result.isFailure) {
                            _lastError.value = result.exceptionOrNull() as? WizError
                        } else {
                            schedulePostControlRefresh(update.mac)
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _lastError.value = WizError.BulbError(getString(Res.string.error_temperature_update, e.message ?: ""), e)
                    }
                }
        }

        // Debounce global brightness changes
        viewModelScope.launch {
            globalBrightnessFlow
                .debounce(WizConstants.GLOBAL_THROTTLE_MS)
                .collect { update ->
                    try {
                        val result = repository.setGlobalBrightness(update.dimming)
                        if (result.isFailure) {
                            _lastError.value = result.exceptionOrNull() as? WizError
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _lastError.value = WizError.BulbError(getString(Res.string.error_global_brightness_update, e.message ?: ""), e)
                    }
                }
        }

        // Debounce global temperature changes
        viewModelScope.launch {
            globalTempFlow
                .debounce(WizConstants.GLOBAL_THROTTLE_MS)
                .collect { update ->
                    try {
                        val result = repository.setGlobalTemperature(update.temp)
                        if (result.isFailure) {
                            _lastError.value = result.exceptionOrNull() as? WizError
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _lastError.value = WizError.BulbError(getString(Res.string.error_global_temperature_update, e.message ?: ""), e)
                    }
                }
        }

        // Periodic state refresh for all bulbs (every 30 seconds)
        viewModelScope.launch {
            while (coroutineContext[Job]?.isActive == true) {
                delay(30000) // 30 seconds
                if (_isAppInForeground.value) {
                    try {
                    val currentBulbs = bulbs.value
                    if (currentBulbs.isNotEmpty()) {
                        currentBulbs.forEach { bulb ->
                            launch {
                                try {
                                    repository.refreshBulb(bulb.mac)
                                } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                                    log.w("BulbViewModel", "Periodic refresh failed for ${bulb.mac}")
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    log.e("BulbViewModel", "Error in periodic refresh cycle", null, e)
                }
            } else {
                log.d("BulbViewModel", "Skipping periodic refresh (app in background)")
            }
            }
        }
    }

    /**
     * Replace the self-managed repository with an externally-provided one.
     */
    fun useRepository(externalRepository: BulbRepository) {
        _repositoryFlow.value = externalRepository
    }

    // ── Discovery Actions ─────────────────────────────────────────────

    fun discover(forceRefresh: Boolean = false) {
        if (_isDiscovering.value) return
        viewModelScope.launch {
            _isDiscovering.value = true
            _lastError.value = null
            try {
                 val result = repository.discoverBulbs(forceRefresh = forceRefresh)
                 if (result.isFailure) {
                     _lastError.value = result.exceptionOrNull() as? WizError
                 }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _lastError.value = WizError.DiscoveryError(getString(Res.string.discovery_failed, e.message ?: ""), e)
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
        viewModelScope.launch {
            _isDiscovering.value = true
            _lastError.value = null
            _discoveredSetupBulbs.value = emptyList()
            try {
                log.i("BulbViewModel", "Starting setup discovery")
                val result = repository.protocolCore.discover()
                if (result.isSuccess) {
                    val found = result.getOrThrow()
                    // Filter out bulbs already in the main list
                    val currentMacs = bulbs.value.map { it.mac }.toSet()
                    _discoveredSetupBulbs.value = found.filter { it.mac !in currentMacs }
                } else {
                    _lastError.value = (result.exceptionOrNull() as? WizError) ?: WizError.UnknownError(result.exceptionOrNull()?.message ?: "Unknown error")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _lastError.value = WizError.DiscoveryError(getString(Res.string.error_setup_discovery_failed, e.message ?: ""), e)
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /**
     * Manually add a discovered bulb to the main list.
     */
    fun addBulbToMain(bulb: WizBulb) {
        viewModelScope.launch {
            try {
                val result = repository.addBulb(bulb)
                if (result.isSuccess) {
                    repository.saveBulbs()
                    // Remove from discovered list
                    _discoveredSetupBulbs.update { it.filter { b -> b.mac != bulb.mac } }
                } else {
                    _lastError.value = result.exceptionOrNull() as? WizError
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _lastError.value = WizError.BulbError(getString(Res.string.error_add_bulb_failed, e.message ?: ""), e)
            }
        }
    }

    /**
     * Manually remove a bulb from the main list.
     */
    fun removeBulbFromMain(mac: String) {
        viewModelScope.launch {
            try {
                val result = repository.removeBulb(mac)
                if (result.isSuccess) {
                    repository.saveBulbs()
                    if (_selectedBulbMac.value == mac) {
                        _selectedBulbMac.value = null
                    }
                } else {
                    _lastError.value = result.exceptionOrNull() as? WizError
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _lastError.value = WizError.BulbError(getString(Res.string.error_remove_bulb_failed, e.message ?: ""), e)
            }
        }
    }

    /**
     * Add a bulb by its IP address manually.
     */
    fun addBulbByIp(ip: String) {
        if (ip.isBlank() || _isDiscovering.value) return
        viewModelScope.launch {
            _isDiscovering.value = true
            _lastError.value = null
            try {
                val result = repository.refreshBulbByIp(ip)
                if (result.isSuccess) {
                    addBulbToMain(result.getOrThrow())
                } else {
                    _lastError.value = result.exceptionOrNull() as? WizError
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _lastError.value = WizError.BulbError(getString(Res.string.error_add_bulb_ip_failed, e.message ?: ""), e)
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
        viewModelScope.launch {
            _isDiscovering.value = true
            _lastError.value = null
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
                _lastError.value = WizError.DiscoveryError(getString(Res.string.error_deep_scan_failed, e.message ?: ""), e)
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
        viewModelScope.launch {
            try {
                // Add all discovered setup bulbs to the main repository using addOrUpdateBulb
                // This preserves any existing user settings (alias, iconType, etc.)
                _discoveredSetupBulbs.value.forEach { bulb ->
                    repository.addOrUpdateBulb(bulb)
                }
                repository.saveBulbs()

                val currentSettings = repository.settings.value
                val newSettings = currentSettings.copy(
                    isOnboardingCompleted = true,
                    isInOnboarding = false
                )
                repository.saveSettings(newSettings)
                
                // Clear the setup discovery list
                _discoveredSetupBulbs.value = emptyList()
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to complete onboarding", null, e)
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

    // ── Global Actions ───────────────────────────────────────────────

    fun toggleAll(targetState: Boolean? = null) {
        repository.resetRateLimiter()
        viewModelScope.launch {
            _isDiscovering.value = true
            try {
                repository.toggleAll(targetState)
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    fun setGlobalBrightness(dimming: Int) {
        repository.resetRateLimiter()
        globalBrightnessFlow.tryEmit(GlobalBrightnessUpdate(dimming))
    }

    fun setGlobalTemperature(temp: Int) {
        repository.resetRateLimiter()
        globalTempFlow.tryEmit(GlobalTempUpdate(temp))
    }
    
    fun setGlobalScene(sceneId: Int) {
        repository.resetRateLimiter()
        viewModelScope.launch {
            repository.setGlobalScene(sceneId)
        }
    }

    fun setGlobalColor(r: Int, g: Int, b: Int) {
        repository.resetRateLimiter()
        viewModelScope.launch {
            repository.setGlobalColor(r, g, b)
        }
    }

    // ── Per-Bulb Actions ─────────────────────────────────────────────

    fun selectBulb(bulb: WizBulb?) {
        _selectedBulbMac.value = bulb?.mac
    }

    fun toggle(mac: String) {
        viewModelScope.launch {
            val result = repository.toggleBulb(mac)
            if (result.isFailure) {
                _lastError.value = result.exceptionOrNull() as? WizError
            } else {
                schedulePostControlRefresh(mac)
            }
        }
    }

    fun setBrightness(mac: String, dimming: Int) {
        brightnessFlow.tryEmit(BrightnessUpdate(mac, dimming))
    }

    fun setTemperature(mac: String, temp: Int) {
        temperatureFlow.tryEmit(TemperatureUpdate(mac, temp))
    }

    fun setColor(mac: String, r: Int, g: Int, b: Int) {
        viewModelScope.launch {
            repository.setColor(mac, r, g, b)
            schedulePostControlRefresh(mac)
        }
    }

    fun setScene(mac: String, sceneId: Int) {
        viewModelScope.launch {
            repository.setScene(mac, sceneId)
            schedulePostControlRefresh(mac)
        }
    }

    fun setAlias(mac: String, alias: String) {
        viewModelScope.launch {
            val result = repository.setAlias(mac, alias)
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = result.exceptionOrNull() as? WizError
            }
        }
    }

    fun setBulbIcon(mac: String, iconType: BulbIconType) {
        viewModelScope.launch {
            val result = repository.updateBulb(mac) { it.copy(iconType = iconType) }
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = result.exceptionOrNull() as? WizError
            }
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        viewModelScope.launch {
            repository.updateSettings(newSettings)
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun requestRename(mac: String) {
        _renamingBulbMac.value = mac
    }

    fun setBulbDetails(newName: String, iconType: BulbIconType) {
        val mac = _renamingBulbMac.value
        if (mac != null) {
            viewModelScope.launch {
                val result = repository.updateBulb(mac) { it.copy(alias = newName, iconType = iconType) }
                if (result.isSuccess) {
                    _renamingBulbMac.value = null
                    repository.saveBulbs()
                } else {
                    _lastError.value = result.exceptionOrNull() as? WizError
                }
            }
        }
    }

    fun cancelRename() {
        _renamingBulbMac.value = null
    }

    fun toggleBulbHidden(mac: String) {
        viewModelScope.launch {
            val result = repository.toggleBulbHidden(mac)
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = result.exceptionOrNull() as? WizError
            }
        }
    }

    fun refreshBulb(mac: String) {
        viewModelScope.launch {
            repository.refreshBulb(mac)
        }
    }

    suspend fun getLogsForExport(): Result<String> {
        return try {
            Result.success(AppLogger("LogExport", false).getAllLogsForExport())
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(WizError.UnknownError("Failed to get logs", e))
        }
    }

    /**
     * Schedule a delayed refresh for a bulb after a control command.
     * Cancels any existing pending refresh for the same bulb to avoid flooding.
     */
    private fun schedulePostControlRefresh(mac: String) {
        pendingRefreshJobs[mac]?.cancel()
        pendingRefreshJobs[mac] = viewModelScope.launch {
            delay(1500L) // Wait for the bulb to process the command
            try {
                repository.refreshBulb(mac)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.w("BulbViewModel", "Post-control refresh failed for $mac")
            } finally {
                pendingRefreshJobs.remove(mac)
            }
        }
    }

    // ── Home Management ─────────────────────────────────────────────

    fun setActiveHome(homeId: String) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                repository.updateSettings(current.copy(activeHomeId = homeId))
                log.i("BulbViewModel", "Active home set to: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to set active home", null, e)
            }
        }
    }

    fun createHome(name: String, bssid: String? = null, ssid: String? = null) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val newHome = WizHome(
                    id = com.rtapps.bulbous.util.currentTimeMillis().toString(),
                    name = name,
                    bssid = bssid,
                    ssid = ssid
                )
                val updated = current.copy(homes = current.homes + newHome)
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Created home: ${newHome.name} (${newHome.id})")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to create home", null, e)
            }
        }
    }

    fun updateHomeBssid(homeId: String, bssid: String?) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(bssid = bssid) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Updated BSSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update home BSSID", null, e)
            }
        }
    }

    fun updateHomeSsid(homeId: String, ssid: String?) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(ssid = ssid) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Updated SSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update home SSID", null, e)
            }
        }
    }

    fun renameHome(homeId: String, newName: String) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(name = newName) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Renamed home $homeId to: $newName")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to rename home", null, e)
            }
        }
    }

    fun deleteHome(homeId: String) {
        if (homeId == "default") return
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                // Move orphaned bulbs to the default home
                repository.moveBulbsFromHome(homeId, "default")
                // Remove the home from settings
                val updatedHomes = current.homes.filter { it.id != homeId }
                val updatedActiveId = if (current.activeHomeId == homeId) "default" else current.activeHomeId
                repository.updateSettings(current.copy(homes = updatedHomes, activeHomeId = updatedActiveId))
                log.i("BulbViewModel", "Deleted home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to delete home", null, e)
            }
        }
    }

    fun moveBulbToHome(mac: String, homeId: String) {
        viewModelScope.launch {
            try {
                repository.updateBulbHome(mac, homeId)
                log.i("BulbViewModel", "Moved bulb $mac to home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to move bulb to home", null, e)
            }
        }
    }

    fun createGroup(name: String, bulbMacs: List<String>, iconType: BulbIconType = BulbIconType.CEILING) {
        viewModelScope.launch {
            try {
                repository.createGroup(name, bulbMacs, iconType)
                log.i("BulbViewModel", "Created group $name with ${bulbMacs.size} bulbs")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to create group", null, e)
            }
        }
    }

    fun deleteGroup(groupId: String) {
        viewModelScope.launch {
            try {
                repository.deleteGroup(groupId)
                log.i("BulbViewModel", "Deleted group $groupId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to delete group", null, e)
            }
        }
    }

    fun flashBulb(ip: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                log.i("BulbViewModel", "Flashing bulb at $ip")
                val control = repository.protocolCore as? WizBulbControl
                val getPilotResult = repository.protocolCore.getPilot(ip)
                if (getPilotResult.isSuccess) {
                    val response = getPilotResult.getOrThrow()
                    val result = response.result
                    if (result != null) {
                        val currentState = result["state"]?.jsonPrimitive?.boolean ?: false
                        val currentDimming = result["dimming"]?.jsonPrimitive?.int ?: 100
                        
                        if (currentState) {
                            val tempDimming = if (currentDimming > 50) 10 else 100
                            control?.setBrightness(ip, tempDimming)
                            delay(600)
                            control?.setBrightness(ip, currentDimming)
                        } else {
                            control?.turnOn(ip, 50)
                            delay(600)
                            control?.turnOff(ip)
                        }
                    } else {
                        control?.pulse(ip, -50, 500)
                    }
                } else {
                    control?.pulse(ip, -50, 500)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.w("BulbViewModel", "Failed to flash bulb at $ip: ${e.message}")
            }
        }
    }

    fun updateHomeOrder(homeId: String, newOrder: List<String>) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updatedHomes = current.homes.map {
                    if (it.id == homeId) it.copy(customOrder = newOrder) else it
                }
                repository.updateSettings(current.copy(homes = updatedHomes))
                log.i("BulbViewModel", "Updated custom order for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update home order", null, e)
            }
        }
    }
    fun setGlassmorphismEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(isGlassmorphismEnabled = enabled)
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Glassmorphism enabled set to: $enabled")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update glassmorphism setting", null, e)
            }
        }
    }
    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(isHapticFeedbackEnabled = enabled)
                repository.updateSettings(updated)
                log.i("BulbViewModel", "Haptic feedback enabled set to: $enabled")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update haptic feedback setting", null, e)
            }
        }
    }
}



