package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizResponse
import com.rtapps.bulbous.network.MeshNetworkManager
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
    private val meshNetworkManager = MeshNetworkManager(protocolCore as? BulbousProtocol ?: BulbousProtocol())
    private val wifiManager = com.rtapps.bulbous.network.WifiManager()
    
    // For backward compatibility
    constructor(protocol: BulbousProtocol, storage: BulbPersistence? = null) : this(protocol, protocol, protocol, storage)
    
    override val bulbs: StateFlow<List<WizBulb>> = _bulbs
    val settings: StateFlow<com.rtapps.bulbous.model.AppSettings> = _settings
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
    
    // Shared methods for both interfaces
    
    override suspend fun getBulb(mac: String): Result<WizBulb> = mutex.withLock {
        _bulbs.value.find { it.mac == mac }?.let {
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
    
    override suspend fun updateBulb(mac: String, update: (WizBulb) -> WizBulb): Result<Unit> = mutex.withLock {
        updateBulbInternal(mac, update)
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
            val currentBulbs = _bulbs.value
            val bulbToRemove = currentBulbs.find { it.mac == mac }
            
            if (bulbToRemove == null) {
                return@withLock Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
            }
            
            removeBulbInternal(mac)
            Result.success(Unit)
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
        return try {
            val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            
            val result = protocolCore.refreshBulb(oldBulb.ip, oldBulb.mac)
            if (result.isSuccess) {
                val refreshedBulb = result.getOrThrow()
                // Preserve the alias, homeId, capabilities, and mark as online
                val finalBulb = refreshedBulb.copy(
                    alias = oldBulb.alias, 
                    homeId = oldBulb.homeId, 
                    isOnline = true,
                    hasRgb = refreshedBulb.hasRgb ?: oldBulb.hasRgb,
                    hasTemp = refreshedBulb.hasTemp ?: oldBulb.hasTemp,
                    cctRange = refreshedBulb.cctRange ?: oldBulb.cctRange,
                    moduleName = refreshedBulb.moduleName ?: oldBulb.moduleName
                )
                mutex.withLock { updateBulbInternal(mac) { finalBulb } }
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
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            
            val result = if (bulb.state) bulbControl.turnOff(bulb.ip) else bulbControl.turnOn(bulb.ip, bulb.dimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(state = !bulb.state) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleBulb", e))
        }
    }
    
    override suspend fun setBrightness(mac: String, dimming: Int): Result<Unit> {
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val result = bulbControl.setBrightness(bulb.ip, dimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(dimming = dimming) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setBrightness", e))
        }
    }
    
    override suspend fun setTemperature(mac: String, temp: Int, dimming: Int?): Result<Unit> {
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val targetDimming = dimming ?: bulb.dimming
            val result = bulbControl.setTemperature(bulb.ip, temp, targetDimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(temp = temp, dimming = targetDimming) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setTemperature", e))
        }
    }
    
    override suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int?): Result<Unit> {
        return try {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            val targetDimming = dimming ?: bulb.dimming
            val result = bulbControl.setColor(bulb.ip, r, g, b, targetDimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(r = r, g = g, b = b, dimming = targetDimming) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "setColor", e))
        }
    }
    
    override suspend fun setScene(mac: String, sceneId: Int): Result<Unit> {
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
                // All bulbs loaded from storage start as offline until verified
                _bulbs.value = res.getOrThrow().map { it.copy(isOnline = false) }
                if (_settings.value.enableMeshNetworking) {
                    meshNetworkManager.syncWithBulbs(_bulbs.value)
                }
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
                    
                    if (_settings.value.enableMeshNetworking) {
                        meshNetworkManager.discoverMeshNetworks(_bulbs.value)
                    }
                    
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
    }
    suspend fun saveBulbs(): Result<Unit> = saveAllBulbs(_bulbs.value)
    
    suspend fun setAlias(mac: String, alias: String): Result<Unit> = updateBulb(mac) { 
        it.copy(alias = alias) 
    }
    
    fun resetRateLimiter() = protocolCore.resetRateLimiter()
    
    private suspend fun updateInternal(action: (List<WizBulb>) -> List<WizBulb>) {
        _bulbs.update(action)
        if (_settings.value.enableMeshNetworking) {
            meshNetworkManager.syncWithBulbs(_bulbs.value)
        }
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
                val bulbsInHome = _bulbs.value.filter { it.homeId == activeHomeId }
                if (bulbsInHome.isEmpty()) return@withLock Pair(emptyList<WizBulb>(), false)
                
                val t = targetState ?: !bulbsInHome.all { it.state }
                _bulbs.update { b -> 
                    b.map { 
                        if (it.homeId == activeHomeId) it.copy(state = t) else it 
                    } 
                }
                Pair(bulbsInHome, t)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                return Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleAll", e))
            }
        }
        
        if (currentBulbs.isEmpty()) return Result.success(Unit)
        
        try {
            kotlinx.coroutines.supervisorScope {
                currentBulbs.forEach { bulb ->
                    launch {
                        if (target) bulbControl.turnOn(bulb.ip, bulb.dimming) else bulbControl.turnOff(bulb.ip)
                    }
                }
            }
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "toggleAll", e))
        }
    }
    
    suspend fun setGlobalBrightness(dimming: Int): Result<Unit> {
        val activeHomeId = _settings.value.activeHomeId
        val bulbs = mutex.withLock {
            _bulbs.update { b -> 
                b.map { 
                    if (it.homeId == activeHomeId && it.state) it.copy(dimming = dimming) else it 
                } 
            }
            _bulbs.value.filter { it.homeId == activeHomeId && it.state }
        }
        kotlinx.coroutines.supervisorScope {
            bulbs.forEach { bulb ->
                launch { bulbControl.setBrightness(bulb.ip, dimming) }
            }
        }
        return Result.success(Unit)
    }
    
    suspend fun setGlobalTemperature(temp: Int): Result<Unit> {
        val activeHomeId = _settings.value.activeHomeId
        val bulbs = mutex.withLock {
            _bulbs.update { b -> 
                b.map { 
                    if (it.homeId == activeHomeId && it.state) it.copy(temp = temp) else it 
                } 
            }
            _bulbs.value.filter { it.homeId == activeHomeId && it.state }
        }
        kotlinx.coroutines.supervisorScope {
            bulbs.forEach { bulb ->
                launch { bulbControl.setTemperature(bulb.ip, temp, bulb.dimming) }
            }
        }
        return Result.success(Unit)
    }
    
    suspend fun setGlobalScene(sceneId: Int): Result<Unit> {
        val activeHomeId = _settings.value.activeHomeId
        val bulbs = mutex.withLock {
            _bulbs.update { b -> 
                b.map { 
                    if (it.homeId == activeHomeId && it.state) it.copy(sceneId = sceneId) else it 
                } 
            }
            _bulbs.value.filter { it.homeId == activeHomeId && it.state }
        }
        kotlinx.coroutines.supervisorScope {
            bulbs.forEach { bulb ->
                launch { bulbControl.setScene(bulb.ip, sceneId) }
            }
        }
        return Result.success(Unit)
    }
    
    suspend fun setGlobalColor(r: Int, g: Int, b: Int): Result<Unit> {
        val activeHomeId = _settings.value.activeHomeId
        val bulbs = mutex.withLock {
            _bulbs.update { bl -> 
                bl.map { 
                    if (it.homeId == activeHomeId && it.state) it.copy(r = r, g = g, b = b) else it 
                } 
            }
            _bulbs.value.filter { it.homeId == activeHomeId && it.state }
        }
        kotlinx.coroutines.supervisorScope {
            bulbs.forEach { bulb ->
                launch { bulbControl.setColor(bulb.ip, r, g, b, bulb.dimming) }
            }
        }
        return Result.success(Unit)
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
    suspend fun getMeshGroups(): Result<Map<String, List<WizBulb>>> = meshNetworkManager.getAllGroups()
    suspend fun createMeshGroup(groupId: String, bulbs: List<WizBulb>): Result<Unit> = meshNetworkManager.createGroup(groupId, bulbs)
    suspend fun removeMeshGroup(groupId: String): Result<Unit> = meshNetworkManager.removeGroup(groupId)
    suspend fun addBulbToMeshGroup(groupId: String, bulb: WizBulb): Result<Unit> = meshNetworkManager.addBulbToGroup(groupId, bulb)
    suspend fun removeBulbFromMeshGroup(groupId: String, bulbMac: String): Result<Unit> = meshNetworkManager.removeBulbFromGroup(groupId, bulbMac)
    suspend fun getMeshGroupForBulb(bulbMac: String): Result<String?> = meshNetworkManager.getGroupForBulb(bulbMac)
    suspend fun sendMeshGroupCommand(groupId: String, method: String, params: Map<String, Any>): Result<Unit> = meshNetworkManager.sendGroupCommand(groupId, method, params)
    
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
        _bulbs.update { list ->
            list.map { bulb ->
                if (bulb.mac == mac) bulb.copy(homeId = homeId) else bulb
            }
        }
        saveAllBulbs(_bulbs.value)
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
