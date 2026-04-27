package com.example.wiztroller.repository

import com.example.wiztroller.AppLogger
import com.example.wiztroller.BulbStorage
import com.example.wiztroller.StoredBulbData
import com.example.wiztroller.getLocalIpAddress
import com.example.wiztroller.model.WizBulb
import com.example.wiztroller.protocol.WizProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.int

/**
 * Single source of truth for bulb state.
 * All operations enforce Dispatchers.IO for network calls.
 * Bulbs are keyed by MAC address (stable across IP changes).
 * 
 * Uses optional BulbStorage for persistence across app restarts.
 * Auto-saves bulb state changes to storage after a debounce period.
 */
@OptIn(FlowPreview::class)
class BulbRepository(
    private val protocol: WizProtocol,
    private val storage: BulbStorage? = null
) {

    private val _bulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    val bulbs: StateFlow<List<WizBulb>> = _bulbs.asStateFlow()
    
    private val log = AppLogger(false)
    
    // Auto-save debounce: save bulb state to storage after 2 seconds of inactivity
    private val saveTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    private val debounceMs = 2000L // 2 seconds
    private val autoSaveScope = CoroutineScope(Dispatchers.IO)

    init {
        // Set up auto-save on changes
        if (storage != null) {
            saveTrigger
                .debounce(debounceMs)
                .onEach {
                    saveBulbs()
                }
                .launchIn(autoSaveScope)
        }
    }

    /**
     * Trigger an auto-save of the current bulb state.
     * Debounced to prevent excessive writes.
     */
    private fun triggerAutoSave() {
        if (storage != null) {
            saveTrigger.tryEmit(Unit)
        }
    }

    /**
     * Load previously stored bulbs from persistence.
     */
    suspend fun loadPersistedBulbs() = withContext(Dispatchers.IO) {
        if (storage == null) return@withContext
        
        try {
            val storedBulbs = storage.loadBulbs()
            if (storedBulbs.isNotEmpty()) {
                log.i("BulbRepository", "Loaded ${storedBulbs.size} persisted bulbs")
                _bulbs.update { existing ->
                    val existingByMac = existing.associateBy { it.mac }
                    val merged = mutableListOf<WizBulb>()
                    existing.forEach { bulb -> merged.add(bulb) }
                    storedBulbs.forEach { stored ->
                        if (existingByMac[stored.mac] == null) {
                            merged.add(stored)
                        }
                    }
                    merged
                }
                
                // Do a quick pull to get current statuses without blocking initialization
                CoroutineScope(Dispatchers.IO).launch {
                    storedBulbs.forEach { stored ->
                        launch { // Run each refresh in parallel
                            try {
                                log.d("BulbRepository", "Doing quick pull for stored bulb ${stored.mac} on startup")
                                refreshBulb(stored.mac)
                            } catch (e: Exception) {
                                log.w("BulbRepository", "Failed to refresh stored bulb ${stored.mac} on startup: ${e.message}")
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            log.e("BulbRepository", "Failed to load persisted bulbs: ${e.message}", e)
        }
    }

    /**
     * Save current bulb list to persistence.
     */
    suspend fun saveBulbs() = withContext(Dispatchers.IO) {
        if (storage == null) return@withContext
        
        try {
            storage.saveBulbs(_bulbs.value)
            log.i("BulbRepository", "Saved ${_bulbs.value.size} bulbs to storage")
        } catch (e: Exception) {
            log.e("BulbRepository", "Failed to save bulbs: ${e.message}", e)
        }
    }

    private suspend fun fetchCapabilities(bulb: WizBulb): WizBulb {
        if (bulb.cctRange != null) return bulb
        
        try {
            val response = protocol.getModelConfig(bulb.ip)
            val result = response?.result ?: return bulb
            
            val cctRangeArray = result["cctRange"]?.jsonArray
            if (cctRangeArray != null && cctRangeArray.size >= 4) {
                val cctRange = cctRangeArray.mapNotNull { it.jsonPrimitive.int }
                if (cctRange.size >= 4) {
                    log.i("BulbRepository", "Fetched capabilities for ${bulb.mac}: $cctRange")
                    return bulb.copy(cctRange = cctRange)
                }
            }
        } catch (e: Exception) {
            log.w("BulbRepository", "Failed to fetch capabilities for ${bulb.mac}: ${e.message}")
        }
        return bulb
    }

    /**
     * Discover all WiZ bulbs on the LAN and merge with existing state.
     * First does UDP broadcast discovery, then checks for any previously known
     * bulbs that weren't found and tries direct IP queries to their last known addresses.
     * Preserves user-assigned aliases from previously known bulbs.
     * 
     * @param forceRefresh If true, ignores cached/persisted bulbs and does fresh discovery only
     */
    suspend fun discoverBulbs(forceRefresh: Boolean = false): List<WizBulb> = withContext(Dispatchers.IO) {
        log.i("BulbRepository", "Starting discovery (forceRefresh=$forceRefresh)")
        
        val discovered = protocol.discover()
        log.i("BulbRepository", "UDP broadcast found ${discovered.size} bulbs")
        
        // If no bulbs found via broadcast, try subnet scanning as last resort
        val scannedBulbs = if (discovered.isEmpty()) {
            // Try to determine subnet from local IP or known bulbs
            val knownList = if (!forceRefresh && storage != null) {
                try { storage.loadBulbs() } catch (e: Exception) { emptyList() }
            } else { emptyList() }
            val subnetPrefix = knownList.firstOrNull()?.ip?.let { ip ->
                val lastDot = ip.lastIndexOf('.')
                if (lastDot > 0) ip.substring(0, lastDot + 1) else null
            } ?: getLocalIpAddress()?.let { localIp ->
                val lastDot = localIp.lastIndexOf('.')
                if (lastDot > 0) localIp.substring(0, lastDot + 1) else null
            }
            
            if (subnetPrefix != null) {
                val scanned = scanSubnet(subnetPrefix)
                log.i("BulbRepository", "Subnet scan found ${scanned.size} bulbs on $subnetPrefix*")
                scanned
            } else {
                log.w("BulbRepository", "Cannot determine subnet prefix - skipping subnet scan")
                emptyList()
            }
        } else {
            emptyList()
        }

        
        val knownBulbs = if (!forceRefresh && storage != null) {
            try {
                val loaded = storage.loadBulbs()
                log.i("BulbRepository", "Loaded ${loaded.size} known bulbs from storage")
                loaded
            } catch (e: Exception) {
                log.w("BulbRepository", "Could not load known bulbs: ${e.message}")
                emptyList()
            }
        } else {
            emptyList()
        }
        
        // Check if any known bulbs weren't found via broadcast
        val knownMacs = knownBulbs.map { it.mac }.toSet()
        val discoveredMacs = discovered.map { it.mac }.toSet()
        val missingMacs = knownMacs - discoveredMacs
        
        val foundMissing = mutableListOf<WizBulb>()
        
        if (missingMacs.isNotEmpty()) {
            log.i("BulbRepository", "${missingMacs.size} known bulbs not found via broadcast, trying direct IP queries")
            
            for (knownBulb in knownBulbs) {
                if (knownBulb.mac in missingMacs) {
                    log.d("BulbRepository", "Trying direct query to ${knownBulb.ip} for MAC ${knownBulb.mac}")
                    val refreshed = protocol.refreshBulb(knownBulb.ip, knownBulb.mac)
                    if (refreshed != null) {
                        log.i("BulbRepository", "Found missing bulb ${knownBulb.mac} at ${knownBulb.ip} via direct query")
                        foundMissing.add(refreshed.copy(alias = knownBulb.alias))
                    } else {
                        log.w("BulbRepository", "Could not reach known bulb ${knownBulb.mac} at ${knownBulb.ip}")
                    }
                }
            }
        }
        
        // Merge all results
        val allFound = discovered + scannedBulbs + foundMissing
        
        // Fetch capabilities for all newly discovered bulbs that don't have them
        // We do this concurrently or one by one. One by one is safer.
        val fullyResolvedBulbs = allFound.map { newBulb ->
            val known = knownBulbs.find { it.mac == newBulb.mac }
            val existingCct = known?.cctRange
            val bulbWithAlias = if (known != null && known.alias.isNotBlank() && newBulb.alias.isBlank()) {
                newBulb.copy(alias = known.alias)
            } else {
                newBulb
            }
            if (existingCct != null) {
                bulbWithAlias.copy(cctRange = existingCct)
            } else {
                fetchCapabilities(bulbWithAlias)
            }
        }

        _bulbs.update { existing ->
            val existingByMac = existing.associateBy { it.mac }.toMutableMap()
            fullyResolvedBulbs.forEach { newBulb ->
                val old = existingByMac[newBulb.mac]
                existingByMac[newBulb.mac] = if (old != null) {
                    newBulb.copy(
                        alias = old.alias.ifBlank { newBulb.alias },
                        cctRange = old.cctRange ?: newBulb.cctRange,
                        temp = newBulb.temp ?: old.temp,
                        r = newBulb.r ?: old.r,
                        g = newBulb.g ?: old.g,
                        b = newBulb.b ?: old.b
                    )
                } else {
                    newBulb
                }
            }
            existingByMac.values.toList()
        }
        
        // Save the updated list if storage is available
        if (storage != null) {
            saveBulbs()
        }
        
        log.i("BulbRepository", "Discovery complete: ${_bulbs.value.size} total bulbs. Launching status pulls.")
        
        // Launch status pulls for all found bulbs to ensure absolute fresh state
        CoroutineScope(Dispatchers.IO).launch {
            val currentBulbs = _bulbs.value
            currentBulbs.forEach { bulb ->
                launch {
                    try {
                        log.d("BulbRepository", "Doing post-discovery pull for ${bulb.mac}")
                        refreshBulb(bulb.mac)
                    } catch (e: Exception) {
                        log.w("BulbRepository", "Post-discovery refresh failed for ${bulb.mac}: ${e.message}")
                    }
                }
            }
        }
        
        _bulbs.value
    }

    /**
     * Refresh state for a single bulb by MAC.
     * First tries the current IP, then falls back to stored IP if different.
     */
    suspend fun refreshBulb(mac: String) = withContext(Dispatchers.IO) {
        val bulb = _bulbs.value.find { it.mac == mac } ?: run {
            log.w("BulbRepository", "refreshBulb: Bulb with MAC $mac not found")
            return@withContext
        }
        
        log.d("BulbRepository", "Refreshing bulb $mac at ${bulb.ip}")
        
        val updated = protocol.refreshBulb(bulb.ip, mac) ?: run {
            log.w("BulbRepository", "refreshBulb: Could not refresh ${bulb.mac} at ${bulb.ip}, trying stored IPs")
            
            if (storage != null) {
                try {
                    val storedBulbs = storage.loadBulbs()
                    val stored = storedBulbs.find { it.mac == mac }
                    if (stored != null && stored.ip != bulb.ip) {
                        log.d("BulbRepository", "Trying stored IP ${stored.ip} for $mac")
                        val fromStored = protocol.refreshBulb(stored.ip, mac)
                        if (fromStored != null) {
                            _bulbs.update { list ->
                                list.map { 
                                    if (it.mac == mac) it.copy(ip = stored.ip) else it 
                                }
                            }
                            triggerAutoSave()
                            return@withContext
                        }
                    }
                } catch (e: Exception) {
                    log.e("BulbRepository", "Failed to check stored IP for $mac", e)
                }
            }
            return@withContext
        }
        
        val fullyResolved = fetchCapabilities(updated.copy(cctRange = bulb.cctRange))
        _bulbs.update { list ->
            list.map { 
                if (it.mac == mac) {
                    fullyResolved.copy(
                        alias = it.alias,
                        cctRange = fullyResolved.cctRange ?: it.cctRange,
                        temp = fullyResolved.temp ?: it.temp,
                        r = fullyResolved.r ?: it.r,
                        g = fullyResolved.g ?: it.g,
                        b = fullyResolved.b ?: it.b
                    )
                } else it 
            }
        }
        
        triggerAutoSave()
        log.d("BulbRepository", "Refreshed bulb $mac: state=${updated.state}, dimming=${updated.dimming}")
    }

    /**
     * Toggle a bulb on/off.
     */
    suspend fun toggleBulb(mac: String) = withContext(Dispatchers.IO) {
        val bulb = _bulbs.value.find { it.mac == mac } ?: run {
            log.w("BulbRepository", "toggleBulb: Bulb with MAC $mac not found")
            return@withContext
        }
        
        log.d("BulbRepository", "Toggling bulb $mac (current state: ${bulb.state})")
        
        val targetState = !bulb.state
        val success = if (targetState) {
            protocol.turnOn(bulb.ip, bulb.dimming)
        } else {
            protocol.turnOff(bulb.ip)
        }
        
        if (success) {
            _bulbs.update { list ->
                list.map { if (it.mac == mac) it.copy(state = targetState) else it }
            }
            triggerAutoSave()
            log.d("BulbRepository", "Toggled bulb $mac to $targetState")
        } else {
            log.w("BulbRepository", "Failed to toggle bulb $mac")
        }
    }

    /**
     * Set brightness for a bulb.
     * Optimistically updates UI for smooth slider experience, then sends command.
     */
    suspend fun setBrightness(mac: String, dimming: Int) = withContext(Dispatchers.IO) {
        _bulbs.update { list ->
            list.map { if (it.mac == mac) it.copy(dimming = dimming) else it }
        }
        triggerAutoSave()
        val bulb = _bulbs.value.find { it.mac == mac } ?: return@withContext
        protocol.setBrightness(bulb.ip, dimming)
        log.d("BulbRepository", "Set brightness for $mac to $dimming")
    }

    /**
     * Set RGB color for a bulb.
     */
    suspend fun setColor(mac: String, r: Int, g: Int, b: Int) = withContext(Dispatchers.IO) {
        val bulb = _bulbs.value.find { it.mac == mac } ?: run {
            log.w("BulbRepository", "setColor: Bulb with MAC $mac not found")
            return@withContext
        }
        if (protocol.setColor(bulb.ip, r, g, b, bulb.dimming)) {
            _bulbs.update { list ->
                list.map {
                    if (it.mac == mac) it.copy(
                        r = r, g = g, b = b,
                        sceneId = 0, temp = null
                    ) else it
                }
            }
            triggerAutoSave()
            log.d("BulbRepository", "Set color for $mac to RGB($r,$g,$b)")
        } else {
            log.w("BulbRepository", "Failed to set color for $mac")
        }
    }

    /**
     * Set color temperature for a bulb.
     */
    suspend fun setTemperature(mac: String, temp: Int) = withContext(Dispatchers.IO) {
        val bulb = _bulbs.value.find { it.mac == mac } ?: run {
            log.w("BulbRepository", "setTemperature: Bulb with MAC $mac not found")
            return@withContext
        }
        if (protocol.setTemperature(bulb.ip, temp, bulb.dimming)) {
            _bulbs.update { list ->
                list.map {
                    if (it.mac == mac) it.copy(
                        temp = temp, sceneId = 0,
                        r = null, g = null, b = null
                    ) else it
                }
            }
            triggerAutoSave()
            log.d("BulbRepository", "Set temperature for $mac to $temp K")
        } else {
            log.w("BulbRepository", "Failed to set temperature for $mac")
        }
    }

    /**
     * Set a scene for a bulb.
     */
    suspend fun setScene(mac: String, sceneId: Int) = withContext(Dispatchers.IO) {
        val bulb = _bulbs.value.find { it.mac == mac } ?: run {
            log.w("BulbRepository", "setScene: Bulb with MAC $mac not found")
            return@withContext
        }
        
        if (sceneId == 0) {
            // Restore previous mode: either RGB or Temp
            val hasRgb = bulb.r != null && bulb.g != null && bulb.b != null
            
            val success = if (hasRgb) {
                protocol.setColor(bulb.ip, bulb.r!!, bulb.g!!, bulb.b!!, bulb.dimming)
            } else {
                val tempToSet = bulb.temp ?: 4000
                protocol.setTemperature(bulb.ip, tempToSet, bulb.dimming)
            }
            
            if (success) {
                _bulbs.update { list ->
                    list.map {
                        if (it.mac == mac) it.copy(sceneId = 0) else it
                    }
                }
                triggerAutoSave()
                log.d("BulbRepository", "Turned off scene for $mac")
            } else {
                log.w("BulbRepository", "Failed to turn off scene for $mac")
            }
        } else {
            if (protocol.setScene(bulb.ip, sceneId)) {
                _bulbs.update { list ->
                    list.map {
                        if (it.mac == mac) it.copy(
                            sceneId = sceneId
                            // Do not nullify r, g, b, temp so we can restore them later
                        ) else it
                    }
                }
                triggerAutoSave()
                log.d("BulbRepository", "Set scene for $mac to $sceneId")
            } else {
                log.w("BulbRepository", "Failed to set scene for $mac")
            }
        }
    }

    /**
     * Set a user-friendly alias for a bulb.
     */
    fun setAlias(mac: String, alias: String) {
        _bulbs.update { list ->
            list.map { if (it.mac == mac) it.copy(alias = alias) else it }
        }
        triggerAutoSave()
        log.d("BulbRepository", "Set alias for $mac to '$alias'")
    }
    

    /**
     * Clear all bulbs from memory and optionally from storage.
     */
    suspend fun clearAll(clearStorage: Boolean = true) = withContext(Dispatchers.IO) {
        _bulbs.value = emptyList()
        if (clearStorage && storage != null) {
            storage.clearBulbs()
        }
        log.i("BulbRepository", "Cleared all bulbs (clearStorage=$clearStorage)")
    }

    /**
     * Scan local subnet as last resort when no bulbs found.
     * Tries all IPs from .2 to .254 based on a subnet prefix.
     * 
     * Uses fast single-shot queries (no retries) with short timeout (500ms).
     * Worst case: ~253 IPs * 500ms = ~126 seconds for a full /24 subnet.
     * Bulbs usually respond quickly, so this is much faster in practice.
     */
    private suspend fun scanSubnet(subnetPrefix: String): List<WizBulb> = withContext(Dispatchers.IO) {
        log.i("BulbRepository", "Scanning subnet: $subnetPrefix")
        val found = mutableListOf<WizBulb>()
        val seenMacs = mutableSetOf<String>()
        
        // Skip router gateway (typically .1), start from .2
        for (i in 2..254) {
            val ip = "${subnetPrefix}$i"
            try {
                // Use single-shot fast query for scanning (no retries, short timeout)
                val response = protocol.getPilotSingleShot(ip)
                val result = response?.result ?: continue
                val mac = result["mac"]?.jsonPrimitive?.content ?: continue
                
                if (mac !in seenMacs) {
                    seenMacs.add(mac)
                    val bulb = WizBulb(
                        ip = ip,
                        mac = mac,
                        state = result["state"]?.jsonPrimitive?.boolean ?: false,
                        dimming = result["dimming"]?.jsonPrimitive?.int ?: 100,
                        sceneId = result["sceneId"]?.jsonPrimitive?.int ?: 0,
                        temp = result["temp"]?.jsonPrimitive?.int,
                        r = result["r"]?.jsonPrimitive?.int,
                        g = result["g"]?.jsonPrimitive?.int,
                        b = result["b"]?.jsonPrimitive?.int,
                        rssi = result["rssi"]?.jsonPrimitive?.int ?: 0,
                        speed = result["speed"]?.jsonPrimitive?.int
                    )
                    found.add(bulb)
                    log.i("BulbRepository", "Found bulb via subnet scan: ${bulb.mac} at $ip")
                }
            } catch (e: Exception) {
                // ignore individual failures - IP is likely not a bulb
            }
        }
        found
    }
}
