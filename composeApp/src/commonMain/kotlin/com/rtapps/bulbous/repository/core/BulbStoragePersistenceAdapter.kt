package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Adapter to convert BulbStorage to BulbPersistence interface.
 * Implements an in-memory cache and debounced write mechanism to optimize performance.
 */
class BulbStoragePersistenceAdapter(private val storage: BulbStorage) : BulbPersistence {
    
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val cacheMutex = Mutex()
    private val bulbCache = MutableStateFlow<Map<String, WizBulb>>(emptyMap())
    private val settingsCache = MutableStateFlow<com.rtapps.bulbous.model.AppSettings?>(null)
    
    private var isInitialized = false
    private val initMutex = Mutex()

    init {
        // Start debounced write for bulbs
        bulbCache
            .drop(1) // Skip initial empty state
            .debounce(1000)
            .onEach { bulbs ->
                saveBulbsToStorage(bulbs.values.toList())
            }
            .launchIn(scope)

        // Start debounced write for settings
        settingsCache
            .filterNotNull()
            .debounce(1000)
            .onEach { settings ->
                saveSettingsToStorage(settings)
            }
            .launchIn(scope)
    }

    private suspend fun ensureInitialized() = initMutex.withLock {
        if (!isInitialized) {
            try {
                val bulbs = storage.loadBulbs()
                bulbCache.value = bulbs.associateBy { it.mac }
                
                val settings = storage.loadSettings()
                settingsCache.value = settings
                
                isInitialized = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // If initialization fails, we'll try again next time
            }
        }
    }

    private suspend fun saveBulbsToStorage(bulbs: List<WizBulb>) {
        try {
            storage.saveBulbs(bulbs)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Log error but don't crash
        }
    }

    private suspend fun saveSettingsToStorage(settings: com.rtapps.bulbous.model.AppSettings) {
        try {
            storage.saveSettings(settings)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Log error but don't crash
        }
    }

    override suspend fun loadAllBulbs(): Result<List<WizBulb>> {
        ensureInitialized()
        return Result.success(bulbCache.value.values.toList())
    }
    
    override suspend fun saveBulb(bulb: WizBulb): Result<Unit> {
        ensureInitialized()
        cacheMutex.withLock {
            val current = bulbCache.value.toMutableMap()
            current[bulb.mac] = bulb
            bulbCache.value = current
        }
        return Result.success(Unit)
    }
    
    override suspend fun saveAllBulbs(bulbs: List<WizBulb>): Result<Unit> {
        ensureInitialized()
        cacheMutex.withLock {
            bulbCache.value = bulbs.associateBy { it.mac }
        }
        return Result.success(Unit)
    }
    
    override suspend fun removeBulb(mac: String): Result<Unit> {
        ensureInitialized()
        cacheMutex.withLock {
            val current = bulbCache.value.toMutableMap()
            current.remove(mac)
            bulbCache.value = current
        }
        return Result.success(Unit)
    }
    
    override suspend fun clearAllBulbs(): Result<Unit> {
        ensureInitialized()
        cacheMutex.withLock {
            bulbCache.value = emptyMap()
        }
        return Result.success(Unit)
    }
    
    override suspend fun getBulb(mac: String): Result<WizBulb> {
        ensureInitialized()
        val bulb = bulbCache.value[mac]
        return if (bulb != null) {
            Result.success(bulb)
        } else {
            Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
        }
    }

    override suspend fun loadSettings(): Result<com.rtapps.bulbous.model.AppSettings> {
        ensureInitialized()
        val settings = settingsCache.value
        return if (settings != null) {
            Result.success(settings)
        } else {
            // Fallback to direct load if cache is somehow null
            try {
                Result.success(storage.loadSettings())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(WizError.UnknownError("Failed to load settings", e))
            }
        }
    }

    override suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings): Result<Unit> {
        ensureInitialized()
        settingsCache.value = settings
        return Result.success(Unit)
    }

    override fun close() {
        scope.cancel()
    }
}



