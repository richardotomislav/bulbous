# Context: Setup Screen Rename Bug

## Relevant Files and Key Snippets

### 1. BulbViewModel.kt - Setup Flow

**Location**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`

#### Rename Function (Lines 452-459)
```kotlin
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
```
**Issue**: Updates `_discoveredSetupBulbs` StateFlow correctly, but state may not propagate properly.

#### Onboarding Completion (Lines 427-443)
```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            // Add all discovered setup bulbs to the main repository
            _discoveredSetupBulbs.value.forEach { bulb ->
                repository.addBulb(bulb)
            }
            repository.saveBulbs()

            val currentSettings = repository.settings.value
            val newSettings = currentSettings.copy(isOnboardingCompleted = true)
            repository.saveSettings(newSettings)
            
            // Clear the setup discovery list
            _discoveredSetupBulbs.value = emptyList()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            log.e("BulbViewModel", "Failed to complete onboarding", null, e)
        }
    }
}
```
**Issue**: Calls `addBulb()` synchronously but doesn't await background `refreshBulb()` coroutines. No error handling for individual `addBulb()` failures.

#### Setup Discovery (Lines 288-310)
```kotlin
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
                _lastError.value = (result.exceptionOrNull() as? WizError) ?: 
                    WizError.UnknownError(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            _lastError.value = WizError.DiscoveryError(
                getString(Res.string.error_setup_discovery_failed, e.message ?: ""), e)
        } finally {
            _isDiscovering.value = false
        }
    }
}
```

#### Deep Scan (Lines 391-444)
```kotlin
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
            _lastError.value = WizError.DiscoveryError(
                getString(Res.string.error_deep_scan_failed, e.message ?: ""), e)
        } finally {
            _isDiscovering.value = false
            _currentScanningIp.value = null
        }
    }
}
```
**Issue**: Bulbs added via callback have `alias = ""` from `parseBulbState()`.

---

### 2. BulbRepository.kt - State Management

**Location**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`

#### Add Bulb Internal (Lines 124-130)
```kotlin
private suspend fun addBulbInternal(bulb: WizBulb) {
    val onlineBulb = bulb.copy(isOnline = true)
    updateInternal { it + onlineBulb }
    _bulbUpdates.emit(onlineBulb)

    // Proactively refresh the newly added bulb to get full capabilities (moduleName, cctRange)
    repositoryScope.launch {
        refreshBulb(onlineBulb.mac)
    }
}
```
**CRITICAL ISSUE**: Launches `refreshBulb()` in background coroutine **without awaiting**. The `refreshBulb()` function may execute after `saveBulbs()` in `completeOnboarding()`, potentially overwriting the alias.

#### Refresh Bulb (Lines 267-289)
```kotlin
override suspend fun refreshBulb(mac: String): Result<Unit> {
    if (mac.startsWith("group_")) {
        // Group handling...
    }
    return try {
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } 
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        
        var result = protocolCore.refreshBulb(oldBulb.ip, oldBulb.mac)
        
        // If direct refresh fails, try broadcast discovery as fallback
        if (result.isFailure) {
            logger.w("BulbRepository", "Direct refresh failed for $mac at ${oldBulb.ip}")
            val discoveryResult = protocolCore.discoverByMac(mac)
            if (discoveryResult.isSuccess) {
                val discoveredBulb = discoveryResult.getOrThrow()
                logger.i("BulbRepository", "Found bulb $mac via discovery fallback")
                result = Result.success(discoveredBulb)
            }
        }

        if (result.isSuccess) {
            val refreshedBulb = result.getOrThrow()
            logger.d("BulbRepository", "Successfully refreshed bulb $mac | State: ${refreshedBulb.state}")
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
```
**Key Logic**: Attempts to preserve alias via `refreshedBulb.copy(alias = oldBulb.alias)`. **If `oldBulb.alias` is blank, the final bulb will have blank alias.**

#### Add Bulb (Lines 108-118)
```kotlin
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
```
**Issue**: Uses mutex, but `addBulbInternal()` does not. Potential for race conditions.

---

### 3. BulbousProtocol.kt - Bulb Parsing

**Location**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/protocol/BulbousProtocol.kt`

#### Parse Bulb State (Lines 55-69)
```kotlin
private fun parseBulbState(ip: String, mac: String, result: JsonObject, systemConfig: JsonObject? = null): WizBulb {
    val cctRange = systemConfig?.get("cctRange")?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
        ?: result["cctRange"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
    val moduleName = systemConfig?.get("moduleName")?.jsonPrimitive?.contentOrNull

    val hasRgb = if (result.containsKey("r") || result.containsKey("g") || result.containsKey("b")) true else null
    val hasTemp = if (result.containsKey("temp") || cctRange != null) true else null

    return WizBulb(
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
        speed = result["speed"]?.jsonPrimitive?.int,
        cctRange = cctRange,
        moduleName = moduleName,
        hasRgb = hasRgb,
        hasTemp = hasTemp
    )
}
```
**CRITICAL ISSUE**: **Does NOT set the `alias` parameter**. WizBulb data class default `alias = ""` is used. This means ALL discovered bulbs start with empty alias.

#### Refresh Bulb (Lines 367-381)
```kotlin
override suspend fun refreshBulb(ip: String, mac: String): Result<WizBulb> {
    val pilotResult = getPilot(ip)
    if (pilotResult.isFailure) {
        return Result.failure(pilotResult.exceptionOrNull() ?: WizError.UnknownError("Failed to refresh bulb state"))
    }
    
    val systemResult = getSystemConfig(ip)
    val systemConfig = if (systemResult.isSuccess) systemResult.getOrThrow().result else null
    
    val response = pilotResult.getOrThrow()
    if (response.result == null) {
        return Result.failure(WizError.ProtocolError("Invalid response from bulb"))
    }
    
    return Result.success(parseBulbState(ip, mac, response.result, systemConfig))
}
```
**Issue**: Returns bulb from `parseBulbState()` which has `alias = ""`. The repository's `refreshBulb()` must copy the alias from old bulb.

---

### 4. BulbousBulb.kt - Data Model

**Location**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/BulbousBulb.kt`

#### Data Class (Lines 11-28)
```kotlin
@Serializable
data class WizBulb(
    val ip: String,
    val mac: String,
    var state: Boolean = false,
    var dimming: Int = 100,
    var sceneId: Int = 0,
    var temp: Int? = null,
    var r: Int? = null,
    var g: Int? = null,
    var b: Int? = null,
    var rssi: Int = 0,
    var speed: Int? = null,
    var alias: String = "",  // DEFAULT: empty string
    val cctRange: List<Int>? = null,
    val moduleName: String? = null,
    val homeId: String = "default",
    var hasRgb: Boolean? = null,
    var hasTemp: Boolean? = null,
    var iconType: BulbIconType = BulbIconType.STANDARD,
    @Transient var isOnline: Boolean = false,
    var isHidden: Boolean = false
)
```

#### Display Name (Lines 36-37)
```kotlin
val displayName: String
    get() = alias.ifBlank { moduleName ?: mac }
```
**CRITICAL**: If `alias` is blank (empty or whitespace), falls back to `moduleName` (ESPXXXXXXXX) or `mac`.

---

### 5. ScanningScreen.kt - UI Interaction

**Location**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ScanningScreen.kt`

#### Rename Dialog (Lines 218-222)
```kotlin
renamingBulb?.let { bulb ->
    RenameDialog(
        initialName = bulb.alias.ifBlank { bulb.displayName },
        initialIconType = bulb.iconType,
        onConfirm = { newName, iconType ->
            viewModel.renameSetupBulb(bulb.mac, newName, iconType)
            renamingBulb = null
        },
        onDismiss = { renamingBulb = null }
    )
}
```
**Issue**: `initialName` uses `bulb.alias.ifBlank { bulb.displayName }`. If alias is blank, shows `displayName` (which is moduleName or mac). User may be seeing ESPXXXXXXXX in the dialog initially.

#### Bulb Display (Lines 174-177)
```kotlin
Text(
    text = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
    style = MaterialTheme.typography.bodyLarge,
    fontWeight = FontWeight.Medium
)
```
**Note**: Uses `default_bulb_name` string resource ("WiZ Light") as fallback, not moduleName.

---

## Important Patterns Already Used

### Pattern 1: StateFlow for State Management
- `_discoveredSetupBulbs` is a `MutableStateFlow<List<WizBulb>>`
- Updates use `.update { }` or `.value = ` for atomic operations
- Collected in UI via `collectAsState()`

### Pattern 2: Immutable Updates
- `renameSetupBulb` uses `current.map { if (it.mac == mac) it.copy(...) else it }`
- Ensures state consistency

### Pattern 3: Background Refresh on Add
- `addBulbInternal` launches `refreshBulb` in background to fetch capabilities
- Uses `repositoryScope.launch` for fire-and-forget

### Pattern 4: Alias Preservation in Refresh
- `refreshBulb` in repository uses `refreshedBulb.copy(alias = oldBulb.alias)`
- Intended to preserve user customizations

---

## Dependencies, Constraints, and Implementation Risks

### Dependencies
- Kotlin Coroutines (StateFlow, Mutex, CoroutineScope)
- Kotlinx Serialization (for persistence)
- Compose Runtime (for UI state)

### Constraints
1. **No blocking calls on main thread**: All network operations must use `Dispatchers.IO`
2. **Thread safety**: StateFlow is thread-safe, but business logic must handle concurrent access
3. **Persistence debounce**: Bulb persistence uses 1-second debounce to avoid excessive writes
4. **Rate limiting**: UDP commands are rate-limited per bulb IP

### Implementation Risks

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Race condition between add and refresh | High | High | Await refresh completion or ensure alias preservation |
| Alias not included in network responses | Certain | Medium | Must preserve locally, never overwrite from network |
| StateFlow update race conditions | Medium | High | Use mutex consistently for all state modifications |
| Persistence not saving alias | Low | High | Verify serialization includes alias field |
| User seeing default names in dialog | Medium | Medium | Use alias for initial name, fallback to displayName |

---

## Key Evidence Summary

1. **Bulbs are discovered with empty alias**: `parseBulbState()` doesn't set alias parameter
2. **Rename updates setup state correctly**: `renameSetupBulb()` properly updates `_discoveredSetupBulbs`
3. **Background refresh launched immediately**: `addBulbInternal()` fires `refreshBulb()` without awaiting
4. **Refresh attempts to preserve alias**: Repository's `refreshBulb()` copies alias from old bulb
5. **Display fallback chain**: `displayName` uses `alias.ifBlank { moduleName ?: mac }`
6. **ESPXXXXXXXX is moduleName**: Bulb's system config returns moduleName like "ESP32XXXXXXXX"

## Most Likely Root Cause

The alias is being lost during the background `refreshBulb()` call that is launched immediately after adding each bulb in `addBulbInternal()`. While the repository's `refreshBulb()` function attempts to preserve the alias via `refreshedBulb.copy(alias = oldBulb.alias)`, there may be:

1. A race condition where `oldBulb` lookup occurs before the bulb is fully synchronized in state
2. The `refreshedBulb` from network always has `alias = ""`, and if `oldBulb.alias` is somehow blank, the final bulb has blank alias
3. Mutex inconsistency causing stale reads of `_bulbs.value`

The fact that `completeOnboarding()` doesn't await the background refresh coroutines means these may complete after persistence, potentially overwriting saved aliases.
