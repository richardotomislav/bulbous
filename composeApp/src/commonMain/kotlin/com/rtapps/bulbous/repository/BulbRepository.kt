package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizResponse
import com.rtapps.bulbous.protocol.BulbousProtocol
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.repository.core.BulbPersistence
import com.rtapps.bulbous.repository.core.BulbStateManager
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Main implementation of the bulb repository.
 * Implements both state management and persistence interfaces.
 */
class BulbRepository(
    val protocolCore: BulbousProtocolCore,
    private val bulbControl: WizBulbControl,
    private val discovery: WizDiscovery,
    private val persistence: BulbPersistence? = null,
    private val repositoryScope: CoroutineScope = CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
) : BulbStateManager, BulbPersistence {
    private val logger = AppLogger("BulbRepository")
    private val mutex = Mutex()
    private val _bulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    private val _bulbUpdates = MutableSharedFlow<WizBulb>(extraBufferCapacity = 100)
    private val _settings = MutableStateFlow(com.rtapps.bulbous.model.AppSettings())
    private val _isScanning = MutableStateFlow(false)
    private val wifiManager = com.rtapps.bulbous.network.WifiManager()
    
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    suspend fun awaitInitialization() {
        _isInitialized.first { it }
    }

    init {
        if (persistence == null) {
            _isInitialized.value = true
        }
    }
    
    // For backward compatibility
    constructor(protocol: BulbousProtocol, storage: BulbPersistence? = null) : this(protocol, protocol, protocol, storage)
    
    override val bulbs: StateFlow<List<WizBulb>> = combine(_bulbs, _settings) { actualBulbs, settings ->
        val virtualBulbs = settings.groups.map { group ->
            val members = actualBulbs.filter { it.mac in group.bulbMacs }
            val isAnyOnline = members.any { it.isOnline }
            val isAnyOn = members.any { it.state }
            
            val avgDimming = if (members.isNotEmpty()) {
                members.map { it.dimming }.average().toInt()
            } else {
                100
            }
            
            val temps = members.mapNotNull { it.temp }
            val avgTemp = if (temps.isNotEmpty()) {
                temps.average().toInt()
            } else {
                null
            }
            
            val rgbBulb = members.firstOrNull { it.supportsRgb }
            val r = rgbBulb?.r
            val g = rgbBulb?.g
            val b = rgbBulb?.b
            
            val supportsRgb = members.any { it.supportsRgb }
            val supportsTemp = members.any { it.supportsTemp }
            
            WizBulb(
                ip = "",
                mac = group.id,
                state = isAnyOn,
                dimming = avgDimming,
                sceneId = members.firstOrNull { it.sceneId != 0 }?.sceneId ?: 0,
                temp = avgTemp,
                r = r,
                g = g,
                b = b,
                rssi = if (members.isNotEmpty()) members.map { it.rssi }.average().toInt().coerceIn(-100, 0) else -60,
                speed = members.firstOrNull { it.speed != null }?.speed,
                alias = group.name,
                homeId = group.homeId,
                hasRgb = supportsRgb,
                hasTemp = supportsTemp,
                iconType = group.iconType,
                isOnline = isAnyOnline
            )
        }
        actualBulbs + virtualBulbs
    }.stateIn(repositoryScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<com.rtapps.bulbous.model.AppSettings> = _settings
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
    
    // Shared methods for both interfaces
    
    override suspend fun getBulb(mac: String): Result<WizBulb> = mutex.withLock {
        bulbs.value.find { it.mac == mac }?.let {
            Result.success(it)
        } ?: Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
    }
    
    override suspend fun addBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
        try {
            if (_bulbs.value.any { it.mac == bulb.mac }) {
                return@withLock Result.failure(WizError.BulbError("Bulb with MAC ${bulb.mac} already exists"))
            }
            
            addBulbInternal(bulb)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "addBulb", e))
        }
    }

    private suspend fun addBulbInternal(bulb: WizBulb) {
        val onlineBulb = bulb.copy(isOnline = true)
        updateInternal { it + onlineBulb }
        _bulbUpdates.emit(onlineBulb)
        
        // Proactively refresh the newly added bulb to get full capabilities (moduleName, cctRange)
        repositoryScope.launch {
            refreshBulb(onlineBulb.mac)
        }
    }
    
    /**
     * Add a new bulb or update an existing one by MAC address.
     * Preserves all existing fields (alias, homeId, iconType, etc.) when updating.
     */
    suspend fun addOrUpdateBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
        try {
            val existingBulb = _bulbs.value.find { it.mac == bulb.mac }
            
            if (existingBulb != null) {
                // Update existing bulb, preserving user-set fields
                val updatedBulb = bulb.copy(
                    alias = bulb.alias.ifBlank { existingBulb.alias },
                    homeId = bulb.homeId.ifBlank { existingBulb.homeId },
                    iconType = if (bulb.iconType == BulbIconType.STANDARD && existingBulb.iconType != BulbIconType.STANDARD) {
                        existingBulb.iconType
                    } else {
                        bulb.iconType
                    },
                    isOnline = true,
                    hasRgb = bulb.hasRgb ?: existingBulb.hasRgb,
                    hasTemp = bulb.hasTemp ?: existingBulb.hasTemp,
                    cctRange = bulb.cctRange ?: existingBulb.cctRange,
                    moduleName = bulb.moduleName ?: existingBulb.moduleName
                )
                updateInternal { list ->
                    list.map { if (it.mac == bulb.mac) updatedBulb else it }
                }
                _bulbUpdates.emit(updatedBulb)
            } else {
                // Add new bulb
                addBulbInternal(bulb)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "addOrUpdateBulb", e))
        }
    }
    
    override suspend fun updateBulb(mac: String, update: (WizBulb) -> WizBulb): Result<Unit> = mutex.withLock {
        if (mac.startsWith("group_")) {
            try {
                val currentSettings = _settings.value
                val group = currentSettings.groups.find { it.id == mac }
                    ?: return@withLock Result.failure(WizError.BulbError("Group $mac not found"))
                
                val currentVirtualBulb = bulbs.value.find { it.mac == mac } ?: WizBulb(
                    ip = "",
                    mac = group.id,
                    alias = group.name,
                    homeId = group.homeId,
                    iconType = group.iconType
                )
                
                val updatedVirtualBulb = update(currentVirtualBulb)
                val updatedGroups = currentSettings.groups.map {
                    if (it.id == mac) {
                        it.copy(
                            name = updatedVirtualBulb.alias,
                            iconType = updatedVirtualBulb.iconType,
                            homeId = updatedVirtualBulb.homeId
                        )
                    } else it
                }
                
                saveSettings(currentSettings.copy(groups = updatedGroups))
                Result.success(Unit)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "updateBulbGroup", e))
            }
        } else {
            updateBulbInternal(mac, update)
        }
    }

    private suspend fun updateBulbInternal(mac: String, update: (WizBulb) -> WizBulb): Result<Unit> {
        try {
            val currentBulbs = _bulbs.value
            val index = currentBulbs.indexOfFirst { it.mac == mac }
            
            if (index == -1) {
                return Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
            }
            
            val oldBulb = currentBulbs[index]
            val newBulb = update(oldBulb)
            
            updateInternal { currentBulbs.toMutableList().apply { set(index, newBulb) } }
            _bulbUpdates.emit(newBulb)
            
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "updateBulb", e))
        }
    }
    
    override suspend fun removeBulb(mac: String): Result<Unit> = mutex.withLock {
        try {
            if (mac.startsWith("group_")) {
                val currentSettings = _settings.value
                val updatedGroups = currentSettings.groups.filter { it.id != mac }
                saveSettings(currentSettings.copy(groups = updatedGroups))
                Result.success(Unit)
            } else {
                val currentBulbs = _bulbs.value
                val bulbToRemove = currentBulbs.find { it.mac == mac }
                
                if (bulbToRemove == null) {
                    return@withLock Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
                }
                
                removeBulbInternal(mac)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "removeBulb", e))
        }
    }

    private suspend fun removeBulbInternal(mac: String) {
        updateInternal { current -> current.filter { it.mac != mac } }
        persistence?.removeBulb(mac)
    }
    
    override suspend fun clearAllBulbs(): Result<Unit> = mutex.withLock {
        try {
            updateInternal { emptyList() }
            persistence?.clearAllBulbs()
            
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "clearAllBulbs", e))
        }
    }
    
    // BulbStateManager specific methods
    
    override suspend fun refreshBulb(mac: String): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val results = coroutineScope {
                    group.bulbMacs.map { memberMac ->
                        async { refreshBulb(memberMac) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to refresh"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "refreshBulbGroup", e))
            }
        }
        return try {
            val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            
            var result = protocolCore.refreshBulb(oldBulb.ip, oldBulb.mac)
            
            // If direct refresh fails, try broadcast discovery as fallback
            if (result.isFailure) {
                logger.w("BulbRepository", "Direct refresh failed for $mac at ${oldBulb.ip}: ${result.exceptionOrNull()?.message}")
                val discoveryResult = protocolCore.discoverByMac(mac)
                if (discoveryResult.isSuccess) {
                    val discoveredBulb = discoveryResult.getOrThrow()
                    logger.i("BulbRepository", "Found bulb $mac via discovery fallback at ${discoveredBulb.ip}")
                    result = Result.success(discoveredBulb)
                } else {
                    logger.w("BulbRepository", "Discovery fallback also failed for $mac: ${discoveryResult.exceptionOrNull()?.message}")
                }
            }

            if (result.isSuccess) {
                val refreshedBulb = result.getOrThrow()
                logger.d("BulbRepository", "Successfully refreshed bulb $mac | State: ${refreshedBulb.state}")
                // Preserve the alias, homeId, iconType, capabilities, and mark as online
                val finalBulb = refreshedBulb.copy(
                    alias = oldBulb.alias, 
                    homeId = oldBulb.homeId, 
                    iconType = oldBulb.iconType,
                    isOnline = true,
                    hasRgb = refreshedBulb.hasRgb ?: oldBulb.hasRgb,
                    hasTemp = refreshedBulb.hasTemp ?: oldBulb.hasTemp,
                    cctRange = refreshedBulb.cctRange ?: oldBulb.cctRange,
                    moduleName = refreshedBulb.moduleName ?: oldBulb.moduleName
                )
                mutex.withLock { 
                    updateBulbInternal(mac) { finalBulb } 
                    // If IP changed, persist it immediately
                    if (refreshedBulb.ip != oldBulb.ip) {
                        saveAllBulbs(_bulbs.value)
                    }
                }
            } else {
                // Network failure: mark bulb as offline
                mutex.withLock { updateBulbInternal(mac) { it.copy(isOnline = false) } }
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Network exception: mark bulb as offline
            try { mutex.withLock { updateBulbInternal(mac) { it.copy(isOnline = false) } } } catch (_: Exception) {}
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "refreshBulb", e))
        }
    }
    
    override suspend fun refreshAllBulbs(): Result<Unit> {
        try {
            val currentBulbs = _bulbs.value
            protocolCore.resetRateLimiter()
            
            kotlinx.coroutines.supervisorScope {
                currentBulbs.forEach { bulb ->
                    launch {
                        refreshBulb(bulb.mac)
                    }
                }
            }
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "refreshAllBulbs", e))
        }
    }
    
    override suspend fun toggleBulb(mac: String): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val groupVirtualBulb = bulbs.value.find { it.mac == mac }
                    ?: return Result.failure(WizError.BulbError("Group bulb $mac not found"))
                val targetState = !groupVirtualBulb.state
                
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async {
                            if (targetState) turnOn(bulb.mac, bulb.dimming) else turnOff(bulb.mac)
                        }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to toggle"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleBulbGroup", e))
            }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetState = !oldBulb.state
        
        // Optimistic update
        mutex.withLock { updateBulbInternal(mac) { it.copy(state = targetState) } }
        
        return try {
            val result = if (oldBulb.state) bulbControl.turnOff(oldBulb.ip) else bulbControl.turnOn(oldBulb.ip, oldBulb.dimming)
            if (result.isFailure) {
                // Rollback on failure
                mutex.withLock { updateBulbInternal(mac) { oldBulb } }
                return Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Toggle failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Rollback on crash
            mutex.withLock { updateBulbInternal(mac) { oldBulb } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleBulb", e))
        }
    }
    
    override suspend fun setBrightness(mac: String, dimming: Int): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { setBrightness(bulb.mac, dimming) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to set brightness"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setBrightnessGroup", e))
            }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        
        // Optimistic update
        mutex.withLock { updateBulbInternal(mac) { it.copy(dimming = dimming) } }
        
        return try {
            val result = bulbControl.setBrightness(oldBulb.ip, dimming)
            if (result.isFailure) {
                // Rollback
                mutex.withLock { updateBulbInternal(mac) { oldBulb } }
                return Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Brightness failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            mutex.withLock { updateBulbInternal(mac) { oldBulb } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setBrightness", e))
        }
    }
    
    override suspend fun setTemperature(mac: String, temp: Int, dimming: Int?): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { setTemperature(bulb.mac, temp, dimming) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to set temperature"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setTemperatureGroup", e))
            }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = dimming ?: oldBulb.dimming
        
        // Optimistic update
        mutex.withLock { updateBulbInternal(mac) { it.copy(temp = temp, dimming = targetDimming) } }
        
        return try {
            val result = bulbControl.setTemperature(oldBulb.ip, temp, targetDimming)
            if (result.isFailure) {
                mutex.withLock { updateBulbInternal(mac) { oldBulb } }
                return Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Temperature failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            mutex.withLock { updateBulbInternal(mac) { oldBulb } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setTemperature", e))
        }
    }
    
    override suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int?): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { setColor(bulb.mac, r, g, b, dimming) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to set color"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setColorGroup", e))
            }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = dimming ?: oldBulb.dimming
        
        // Optimistic update
        mutex.withLock { updateBulbInternal(mac) { it.copy(r = r, g = g, b = b, dimming = targetDimming) } }
        
        return try {
            val result = bulbControl.setColor(oldBulb.ip, r, g, b, targetDimming)
            if (result.isFailure) {
                mutex.withLock { updateBulbInternal(mac) { oldBulb } }
                return Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Color failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            mutex.withLock { updateBulbInternal(mac) { oldBulb } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setColor", e))
        }
    }
    
    override suspend fun setScene(mac: String, sceneId: Int): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { setScene(bulb.mac, sceneId) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to set scene"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setSceneGroup", e))
            }
        }
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val result = bulbControl.setScene(bulb.ip, sceneId)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(sceneId = sceneId) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setScene", e))
        }
    }
    
    override suspend fun turnOn(mac: String, dimming: Int?): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { turnOn(bulb.mac, dimming) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to turn on"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "turnOnGroup", e))
            }
        }
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val targetDimming = dimming ?: bulb.dimming
            val result = bulbControl.turnOn(bulb.ip, targetDimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(state = true, dimming = targetDimming) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "turnOn", e))
        }
    }
    
    override suspend fun turnOff(mac: String): Result<Unit> {
        if (mac.startsWith("group_")) {
            return try {
                val group = _settings.value.groups.find { it.id == mac }
                    ?: return Result.failure(WizError.BulbError("Group $mac not found"))
                val members = _bulbs.value.filter { it.mac in group.bulbMacs && it.isOnline }
                if (members.isEmpty()) return Result.success(Unit)
                
                val results = coroutineScope {
                    members.map { bulb ->
                        async { turnOff(bulb.mac) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in group failed to turn off"))
                } else {
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "turnOffGroup", e))
            }
        }
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val result = bulbControl.turnOff(bulb.ip)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(state = false) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "turnOff", e))
        }
    }
    
    // BulbPersistence specific methods
    
    override suspend fun loadAllBulbs(): Result<List<WizBulb>> = mutex.withLock {
        try {
            val res = persistence?.loadAllBulbs() ?: Result.success(emptyList())
            if (res.isSuccess) {
                val persistedBulbs = res.getOrThrow()
                val currentBulbs = _bulbs.value
                
                // Merge persisted bulbs with current state to avoid marking already-online bulbs as offline
                val mergedBulbs = persistedBulbs.map { persisted ->
                    val existing = currentBulbs.find { it.mac == persisted.mac }
                    if (existing != null && existing.isOnline) {
                        // Preserve online status and current IP if we already found it
                        persisted.copy(isOnline = true, ip = existing.ip)
                    } else {
                        persisted
                    }
                }
                _bulbs.value = mergedBulbs
                logger.i("BulbRepository", "Loaded ${mergedBulbs.size} bulbs from persistence | ${mergedBulbs.joinToString { "${it.mac}(online=${it.isOnline}, name=${it.displayName})" }}")
            }
            res
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "loadAllBulbs", e))
        }
    }
    
    override suspend fun saveBulb(bulb: WizBulb): Result<Unit> = persistence?.saveBulb(bulb) ?: Result.success(Unit)
    override suspend fun saveAllBulbs(bulbs: List<WizBulb>): Result<Unit> = persistence?.saveAllBulbs(bulbs) ?: Result.success(Unit)
    
    override suspend fun loadSettings(): Result<com.rtapps.bulbous.model.AppSettings> {
        val res = persistence?.loadSettings() ?: Result.success(com.rtapps.bulbous.model.AppSettings())
        if (res.isSuccess) {
            _settings.value = res.getOrThrow()
        }
        return res
    }
    
    override suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings): Result<Unit> {
        _settings.value = settings
        return persistence?.saveSettings(settings) ?: Result.success(Unit)
    }

    // Custom Repository methods
    
    suspend fun discoverBulbs(forceRefresh: Boolean = false): Result<List<WizBulb>> {
        _isScanning.value = true
        val result = try {
            protocolCore.resetRateLimiter()
            val discoveredResult = discovery.discover()
            if (discoveredResult.isFailure) {
                discoveredResult
            } else {
                mutex.withLock {
                    val discoveredBulbs = discoveredResult.getOrThrow()
                    if (forceRefresh) _bulbs.value = emptyList()
                    
                    discoveredBulbs.forEach { bulb ->
                        val onlineBulb = bulb.copy(isOnline = true)
                        if (_bulbs.value.none { it.mac == bulb.mac }) {
                            _bulbs.update { it + onlineBulb }
                        } else {
                            // Bulb already known: update state and mark as online, preserving capabilities
                            _bulbs.update { list ->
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
                    
                    // Mesh discovery removed
                    
                    // Persist bulbs found during discovery
                    saveAllBulbs(_bulbs.value)
                    
                    Result.success(_bulbs.value)
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "discoverBulbs", e))
        } finally {
            _isScanning.value = false
        }
        
        if (result.isSuccess) {
            kotlinx.coroutines.supervisorScope {
                result.getOrThrow().forEach { bulb ->
                    launch { refreshBulb(bulb.mac) }
                }
            }
        }
        return result
    }
    
    suspend fun loadPersistedBulbs() {
        loadSettings()
        loadAllBulbs()
        _isInitialized.value = true
    }
    suspend fun saveBulbs(): Result<Unit> = saveAllBulbs(_bulbs.value)
    
    suspend fun setAlias(mac: String, alias: String): Result<Unit> = updateBulb(mac) { 
        it.copy(alias = alias) 
    }
    
    suspend fun setBulbHidden(mac: String, isHidden: Boolean): Result<Unit> = updateBulb(mac) { 
        it.copy(isHidden = isHidden) 
    }
    
    suspend fun toggleBulbHidden(mac: String): Result<Unit> = updateBulb(mac) { 
        it.copy(isHidden = !it.isHidden) 
    }
    
    fun resetRateLimiter() = protocolCore.resetRateLimiter()
    
    private suspend fun updateInternal(action: (List<WizBulb>) -> List<WizBulb>) {
        _bulbs.update(action)
    }

    private fun scheduleResponsivePoll(mac: String) {
        repositoryScope.launch {
            kotlinx.coroutines.delay(300)
            refreshBulb(mac)
        }
    }

    private suspend fun update(action: (List<WizBulb>) -> List<WizBulb>): Result<Unit> = mutex.withLock {
        try {
            updateInternal(action)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "update", e))
        }
    }

    suspend fun toggleAll(targetState: Boolean? = null): Result<Unit> {
        val activeHomeId = _settings.value.activeHomeId
        val (currentBulbs, target) = mutex.withLock {
            try {
                val bulbsInHome = _bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }
                if (bulbsInHome.isEmpty()) return@withLock Pair(emptyList<WizBulb>(), false)
                
                val t = targetState ?: !bulbsInHome.all { it.state }
                _bulbs.update { b -> 
                    b.map { 
                        if (it.homeId == activeHomeId && !it.isHidden) it.copy(state = t) else it 
                    } 
                }
                Pair(bulbsInHome, t)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                return Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleAll", e))
            }
        }
        
        return executeGlobalAction(currentBulbs, "toggle") { bulb ->
            if (target) bulbControl.turnOn(bulb.ip, bulb.dimming) else bulbControl.turnOff(bulb.ip)
        }
    }
    
    private suspend fun updateAndGetActiveHomeBulbs(
        update: (WizBulb) -> WizBulb
    ): List<WizBulb> {
        val activeHomeId = _settings.value.activeHomeId
        return mutex.withLock {
            _bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.homeId == activeHomeId && bulb.state && !bulb.isHidden) {
                        update(bulb)
                    } else {
                        bulb
                    }
                }
            }
            _bulbs.value.filter { it.homeId == activeHomeId && it.state && !it.isHidden }
        }
    }

    suspend fun setGlobalBrightness(dimming: Int): Result<Unit> {
        val bulbs = updateAndGetActiveHomeBulbs { it.copy(dimming = dimming) }
        return executeGlobalAction(bulbs, "set brightness") { bulb ->
            bulbControl.setBrightness(bulb.ip, dimming)
        }
    }
    
    suspend fun setGlobalTemperature(temp: Int): Result<Unit> {
        val bulbs = updateAndGetActiveHomeBulbs { it.copy(temp = temp) }
        return executeGlobalAction(bulbs, "set temperature") { bulb ->
            bulbControl.setTemperature(bulb.ip, temp, bulb.dimming)
        }
    }
    
    suspend fun setGlobalScene(sceneId: Int): Result<Unit> {
        val bulbs = updateAndGetActiveHomeBulbs { it.copy(sceneId = sceneId) }
        return executeGlobalAction(bulbs, "set scene") { bulb ->
            bulbControl.setScene(bulb.ip, sceneId)
        }
    }
    
    suspend fun setGlobalColor(r: Int, g: Int, b: Int): Result<Unit> {
        val bulbs = updateAndGetActiveHomeBulbs { it.copy(r = r, g = g, b = b) }
        return executeGlobalAction(bulbs, "set color") { bulb ->
            bulbControl.setColor(bulb.ip, r, g, b, bulb.dimming)
        }
    }

    private suspend fun executeGlobalAction(
        bulbs: List<WizBulb>,
        actionName: String,
        action: suspend (WizBulb) -> Result<Boolean>
    ): Result<Unit> = coroutineScope {
        if (bulbs.isEmpty()) return@coroutineScope Result.success(Unit)
        
        val deferreds = bulbs.map { bulb ->
            async { action(bulb) }
        }
        
        var failures = 0
        var firstError: Throwable? = null
        
        for (deferred in deferreds) {
            val result = deferred.await()
            if (result.isFailure) {
                failures++
                if (firstError == null) firstError = result.exceptionOrNull()
            }
        }
        
        if (failures == bulbs.size && bulbs.isNotEmpty()) {
            Result.failure(WizError.BulbError("All bulbs failed to $actionName: ${firstError?.message}", firstError))
        } else {
            if (failures > 0) {
                logger.w("BulbRepository", "$failures/${bulbs.size} bulbs failed to $actionName")
            }
            Result.success(Unit)
        }
    }
    
    suspend fun discoverByMac(mac: String): Result<WizBulb> = mutex.withLock {
        protocolCore.resetRateLimiter()
        val result = discovery.discoverByMac(mac)
        if (result.isSuccess) addBulb(result.getOrThrow())
        result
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
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "refreshBulbByIp", e))
        }
    }
    
    // Mesh network methods
    
    init {
        repositoryScope.launch {
            _bulbUpdates
                .debounce(1000)
                .collect { 
                    try {
                        saveAllBulbs(_bulbs.value)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        logger.w("Persistence", "Failed to save debounced update", context = mapOf("error" to (e.message ?: "Unknown")))
                    }
                }
        }

        // Start Wi-Fi Home Detection loop
        repositoryScope.launch {
            while (true) {
                try {
                    val settings = _settings.value
                    if (settings.autoSwitchHome) {
                        val currentBssid = wifiManager.getCurrentBSSID()
                        val currentSsid = wifiManager.getCurrentSSID()
                        
                        if (currentBssid != null || currentSsid != null) {
                            val matchedHome = settings.homes.find { home ->
                                val bssidMatch = currentBssid != null && home.bssid?.equals(currentBssid, ignoreCase = true) == true
                                val ssidMatch = currentSsid != null && home.ssid?.equals(currentSsid, ignoreCase = true) == true
                                bssidMatch || ssidMatch
                            }
                            
                            if (matchedHome != null && matchedHome.id != settings.activeHomeId) {
                                logger.i("HomeDetection", "Auto-switching home to ${matchedHome.name} based on Wi-Fi (BSSID: $currentBssid, SSID: $currentSsid)")
                                updateSettings(settings.copy(activeHomeId = matchedHome.id))
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    logger.w("HomeDetection", "Detection loop error", context = mapOf("error" to (e.message ?: "Unknown")))
                }
                kotlinx.coroutines.delay(20000) // Check every 20 seconds
            }
        }
    }

    // ── Home Management ─────────────────────────────────────────────

    /**
     * Update and persist app settings.
     */
    override suspend fun updateSettings(newSettings: com.rtapps.bulbous.model.AppSettings) {
        saveSettings(newSettings)
    }

    /**
     * Move all bulbs from one home to another.
     * Used when deleting a home to reassign orphaned bulbs.
     */
    override suspend fun moveBulbsFromHome(fromHomeId: String, toHomeId: String): Result<Unit> = mutex.withLock {
        try {
            _bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.homeId == fromHomeId) bulb.copy(homeId = toHomeId) else bulb
                }
            }
            saveAllBulbs(_bulbs.value)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "moveBulbsFromHome", e))
        }
    }

    /**
     * Move a single bulb to a different home.
     */
    override suspend fun updateBulbHome(mac: String, homeId: String): Result<Unit> = mutex.withLock {
        if (mac.startsWith("group_")) {
            try {
                val currentSettings = _settings.value
                val updatedGroups = currentSettings.groups.map {
                    if (it.id == mac) it.copy(homeId = homeId) else it
                }
                saveSettings(currentSettings.copy(groups = updatedGroups))
                Result.success(Unit)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "updateBulbHomeGroup", e))
            }
        } else {
            _bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.mac == mac) bulb.copy(homeId = homeId) else bulb
                }
            }
            saveAllBulbs(_bulbs.value)
        }
    }

    suspend fun createGroup(
        name: String,
        bulbMacs: List<String>,
        iconType: com.rtapps.bulbous.model.BulbIconType = com.rtapps.bulbous.model.BulbIconType.CEILING
    ): Result<Unit> = mutex.withLock {
        try {
            val currentSettings = _settings.value
            val groupId = "group_${com.rtapps.bulbous.util.currentTimeMillis()}"
            val newGroup = com.rtapps.bulbous.model.BulbGroup(
                id = groupId,
                name = name,
                bulbMacs = bulbMacs,
                homeId = currentSettings.activeHomeId,
                iconType = iconType
            )
            val updatedGroups = currentSettings.groups + newGroup
            saveSettings(currentSettings.copy(groups = updatedGroups))
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "createGroup", e))
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> = mutex.withLock {
        try {
            val currentSettings = _settings.value
            val updatedGroups = currentSettings.groups.filter { it.id != groupId }
            saveSettings(currentSettings.copy(groups = updatedGroups))
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "deleteGroup", e))
        }
    }

    /**
     * Cleans up repository resources and cancels background coroutines.
     */
    override fun close() {
        logger.i("BulbRepository", "Closing repository and canceling scope")
        repositoryScope.cancel()
        persistence?.close()
        protocolCore.close()
    }
}
