package com.example.wiztroller.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wiztroller.AppLogger
import com.example.wiztroller.BulbStorage
import com.example.wiztroller.model.WizBulb
import com.example.wiztroller.model.WizConstants
import com.example.wiztroller.protocol.WizProtocol
import com.example.wiztroller.repository.BulbRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * ViewModel for the WiZ controller UI.
 * Wraps BulbRepository for Compose consumption.
 * Throttles slider changes to prevent UDP flooding.
 * 
 * Supports two modes:
 * - Self-managed (Desktop): creates its own protocol/repository
 * - Shared (Android): uses an externally-provided repository via [useRepository]
 * 
 * @param storage Optional storage for persisting known bulbs (desktop)
 */
@OptIn(FlowPreview::class)
class BulbViewModel(storage: BulbStorage? = null) : ViewModel() {

    private val log = AppLogger(false)

    // Default self-managed instances (used on Desktop)
    private var ownedProtocol: WizProtocol? = WizProtocol()
    private var ownedStorage: BulbStorage? = storage

    private var _repository: BulbRepository = BulbRepository(ownedProtocol!!, ownedStorage)
    val repository: BulbRepository get() = _repository

    val bulbs: StateFlow<List<WizBulb>> get() = _repository.bulbs

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _selectedBulb = MutableStateFlow<WizBulb?>(null)
    val selectedBulb: StateFlow<WizBulb?> = _selectedBulb.asStateFlow()
    // Rename dialog state
    private val _renamingBulbMac = MutableStateFlow<String?>(null)
    val renamingBulbMac: StateFlow<String?> = _renamingBulbMac.asStateFlow()


    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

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

    init {
        // Load persisted bulbs on startup
        viewModelScope.launch {
            try {
                _repository.loadPersistedBulbs()
                log.i("BulbViewModel", "Loaded persisted bulbs on startup")
            } catch (e: Exception) {
                log.e("BulbViewModel", "Failed to load persisted bulbs", e)
            } finally {
                _isInitializing.value = false
            }
        }

        // Debounce brightness slider changes to ~100ms
        viewModelScope.launch {
            brightnessFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    _repository.setBrightness(update.mac, update.dimming)
                }
        }

        // Debounce temperature slider changes
        viewModelScope.launch {
            temperatureFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    _repository.setTemperature(update.mac, update.temp)
                }
        }

        // Debounce global brightness changes
        viewModelScope.launch {
            globalBrightnessFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    bulbs.value.forEach { bulb ->
                        if (bulb.state) {
                            _repository.setBrightness(bulb.mac, update.dimming)
                        }
                    }
                }
        }

        // Debounce global temperature changes
        viewModelScope.launch {
            globalTempFlow
                .debounce(WizConstants.SLIDER_THROTTLE_MS)
                .collect { update ->
                    bulbs.value.forEach { bulb ->
                        if (bulb.state) {
                            _repository.setTemperature(bulb.mac, update.temp)
                        }
                    }
                }
        }

        // Periodic state refresh for all bulbs (every 30 seconds)
        // This ensures UI stays in sync with actual bulb states
        viewModelScope.launch {
            val job = coroutineContext[Job]!!
            while (job.isActive) {
                delay(30000) // 30 seconds
                try {
                    val currentBulbs = bulbs.value
                    if (currentBulbs.isNotEmpty()) {
                        // Refresh each bulb's state
                        currentBulbs.forEach { bulb ->
                            try {
                                _repository.refreshBulb(bulb.mac)
                            } catch (e: Exception) {
                                // Individual bulb refresh failed, continue with others
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Refresh cycle failed, will retry next cycle
                }
            }
        }
    }

    /**
     * Replace the self-managed repository with an externally-provided one.
     * Used on Android to share state between the Activity and Services
     * via the Application singleton.
     */
    fun useRepository(externalRepository: BulbRepository) {
        ownedProtocol = null
        ownedStorage = null
        _repository = externalRepository
    }

    // ── Discovery Actions ─────────────────────────────────────────────

    /**
     * Normal discovery - uses UDP broadcast, then falls back to direct queries
     * for any previously known bulbs that weren't found.
     */
    fun discover() {
        discover(forceRefresh = false)
    }

    /**
     * Discovery with option to force refresh (ignore cached known bulbs).
     * 
     * @param forceRefresh If true, skips checking previously known bulbs and does
     *                     a fresh UDP broadcast discovery only.
     */
    fun discover(forceRefresh: Boolean = false) {
        if (_isDiscovering.value) return
        viewModelScope.launch {
            _isDiscovering.value = true
            _error.value = null
            try {
                log.i("BulbViewModel", "Starting discovery (forceRefresh=$forceRefresh)")
                _repository.discoverBulbs(forceRefresh = forceRefresh)
                if (bulbs.value.isEmpty()) {
                    _error.value = "No bulbs found. Make sure you're on the same network and 'Allow local communication' is enabled in the WiZ app."
                }
            } catch (e: Exception) {
                _error.value = "Discovery failed: ${e.message}"
                log.e("BulbViewModel", "Discovery failed", e)
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /**
     * Re-scan for all bulbs including those previously found.
     * This is a full refresh that queries all known bulb IPs directly.
     */
    fun rescanAll() {
        if (_isDiscovering.value) return
        viewModelScope.launch {
            _isDiscovering.value = true
            _error.value = null
            try {
                log.i("BulbViewModel", "Starting full re-scan")
                // Force refresh will skip the known bulbs fallback
                _repository.discoverBulbs(forceRefresh = true)
                if (bulbs.value.isEmpty()) {
                    _error.value = "No bulbs found after re-scan. Check network connectivity."
                }
            } catch (e: Exception) {
                _error.value = "Re-scan failed: ${e.message}"
                log.e("BulbViewModel", "Re-scan failed", e)
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    // ── Global Actions ───────────────────────────────────────────────

    /**
     * Toggle ALL bulbs on/off.
     * If targetState is true, turns all bulbs ON. If false, turns all OFF.
     * If null, smart toggle: if ALL on → ALL off, otherwise ALL on.
     */
    fun toggleAll(targetState: Boolean? = null) {
        val currentBulbs = bulbs.value
        if (currentBulbs.isEmpty()) return

        val allOn = currentBulbs.all { it.state }
        val actualTargetState = targetState ?: !allOn

        viewModelScope.launch {
            try {
                currentBulbs.forEach { bulb ->
                    if (bulb.state != actualTargetState) {
                        _repository.toggleBulb(bulb.mac)
                    }
                }
            } catch (e: Exception) {
                _error.value = "Global toggle failed: ${e.message}"
                log.e("BulbViewModel", "Global toggle failed", e)
            }
        }
    }

    /**
     * Set brightness for ALL bulbs that are ON.
     * Uses throttled debounce.
     */
    fun setGlobalBrightness(dimming: Int) {
        globalBrightnessFlow.tryEmit(GlobalBrightnessUpdate(dimming))
    }

    /**
     * Set temperature for ALL bulbs that are ON.
     * Uses throttled debounce.
     */
    fun setGlobalTemperature(temp: Int) {
        globalTempFlow.tryEmit(GlobalTempUpdate(temp))
    }

    /**
     * Set color for ALL bulbs that are ON.
     */
    fun setGlobalColor(r: Int, g: Int, b: Int) {
        viewModelScope.launch {
            try {
                bulbs.value.forEach { bulb ->
                    if (bulb.state) {
                        _repository.setColor(bulb.mac, r, g, b)
                    }
                }
            } catch (e: Exception) {
                _error.value = "Global color failed: ${e.message}"
                log.e("BulbViewModel", "Global color failed", e)
            }
        }
    }

    // ── Per-Bulb Actions ─────────────────────────────────────────────

    fun selectBulb(bulb: WizBulb?) {
        _selectedBulb.value = bulb
    }

    fun toggle(mac: String) {
        viewModelScope.launch {
            try {
                _repository.toggleBulb(mac)
                updateSelectedBulb(mac)
            } catch (e: Exception) {
                _error.value = "Toggle failed: ${e.message}"
                log.e("BulbViewModel", "Toggle failed for $mac", e)
            }
        }
    }

    /**
     * Throttled brightness change — safe to call rapidly from sliders.
     */
    fun setBrightness(mac: String, dimming: Int) {
        brightnessFlow.tryEmit(BrightnessUpdate(mac, dimming))
    }

    /**
     * Throttled temperature change.
     */
    fun setTemperature(mac: String, temp: Int) {
        temperatureFlow.tryEmit(TemperatureUpdate(mac, temp))
    }

    fun setColor(mac: String, r: Int, g: Int, b: Int) {
        viewModelScope.launch {
            try {
                _repository.setColor(mac, r, g, b)
                updateSelectedBulb(mac)
            } catch (e: Exception) {
                _error.value = "Set color failed: ${e.message}"
                log.e("BulbViewModel", "Set color failed for $mac", e)
            }
        }
    }

    fun setScene(mac: String, sceneId: Int) {
        viewModelScope.launch {
            try {
                _repository.setScene(mac, sceneId)
                updateSelectedBulb(mac)
            } catch (e: Exception) {
                _error.value = "Set scene failed: ${e.message}"
                log.e("BulbViewModel", "Set scene failed for $mac", e)
            }
        }
    }

    fun setAlias(mac: String, alias: String) {
        _repository.setAlias(mac, alias)
        updateSelectedBulb(mac)
        viewModelScope.launch {
            _repository.saveBulbs()
        }
    }

    fun clearError() {
        _error.value = null
    }

    // ── Rename Actions ───────────────────────────────────────────────

    /**
     * Request to rename a bulb. Shows rename dialog.
     */
    fun requestRename(mac: String) {
        _renamingBulbMac.value = mac
    }

    /**
     * Set new name for bulb being renamed.
     */
    fun setNewName(newName: String) {
        _renamingBulbMac.value?.let { mac ->
            _repository.setAlias(mac, newName)
            _renamingBulbMac.value = null
        }
    }

    /**
     * Cancel rename operation.
     */
    fun cancelRename() {
        _renamingBulbMac.value = null
    }

    /**
     * Refresh a single bulb's state from the network.
     */
    fun refreshBulb(mac: String) {
        viewModelScope.launch {
            try {
                _repository.refreshBulb(mac)
                updateSelectedBulb(mac)
            } catch (e: Exception) {
                _error.value = "Refresh failed: ${e.message}"
                log.e("BulbViewModel", "Refresh failed for $mac", e)
            }
        }
    }

    private fun updateSelectedBulb(mac: String) {
        if (_selectedBulb.value?.mac == mac) {
            _selectedBulb.value = bulbs.value.find { it.mac == mac }
        }
    }

    suspend fun getLogsForExport(): String {
        return try {
            AppLogger(false).getAllLogsForExport()
        } catch (e: Exception) {
            "Failed to get logs: ${e.message}"
        }
    }
}
