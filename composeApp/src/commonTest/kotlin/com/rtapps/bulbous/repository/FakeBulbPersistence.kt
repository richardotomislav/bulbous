package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.repository.core.BulbPersistence

/**
 * In-memory fake for [BulbPersistence] — the seam [BulbRepository] uses for persistence
 * (see [com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter] which normally
 * wraps the platform `expect class BulbStorage`). Faking at the [BulbPersistence] interface
 * directly is cleaner than faking the platform storage class, since [BulbRepository] only
 * ever talks to [BulbPersistence].
 *
 * No coroutine dispatch tricks, no debounce — writes are synchronous and immediately visible,
 * which keeps repository tests deterministic under `runTest`.
 */
class FakeBulbPersistence : BulbPersistence {

    private val bulbsByMac = linkedMapOf<String, WizBulb>()
    private var settings = AppSettings()

    var closeCallCount: Int = 0
        private set

    /** Counts [saveAllBulbs] invocations — used to assert no-op refreshes skip persistence. */
    var saveAllBulbsCallCount: Int = 0
        private set

    /** Counts [saveSettings] invocations — used to assert quiet refresh cycles write nothing. */
    var saveSettingsCallCount: Int = 0
        private set

    /**
     * Optional hook awaited before each [saveSettings] write — lets tests park a settings write
     * mid-flight (deterministic interleaving without sleeps).
     */
    var beforeSaveSettings: (suspend () -> Unit)? = null

    /** Seed bulbs as if they were already persisted from a previous app run. */
    fun seedBulbs(bulbs: List<WizBulb>) {
        bulbs.forEach { bulbsByMac[it.mac] = it }
    }

    /** Seed settings as if they were already persisted from a previous app run. */
    fun seedSettings(newSettings: AppSettings) {
        settings = newSettings
    }

    override suspend fun loadAllBulbs(): Result<List<WizBulb>> = Result.success(bulbsByMac.values.toList())

    override suspend fun saveBulb(bulb: WizBulb): Result<Unit> {
        bulbsByMac[bulb.mac] = bulb
        return Result.success(Unit)
    }

    override suspend fun saveAllBulbs(bulbs: List<WizBulb>): Result<Unit> {
        saveAllBulbsCallCount++
        bulbsByMac.clear()
        bulbs.forEach { bulbsByMac[it.mac] = it }
        return Result.success(Unit)
    }

    override suspend fun removeBulb(mac: String): Result<Unit> {
        bulbsByMac.remove(mac)
        return Result.success(Unit)
    }

    override suspend fun clearAllBulbs(): Result<Unit> {
        bulbsByMac.clear()
        return Result.success(Unit)
    }

    override suspend fun getBulb(mac: String): Result<WizBulb> =
        bulbsByMac[mac]?.let { Result.success(it) } ?: Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))

    override suspend fun loadSettings(): Result<AppSettings> = Result.success(settings)

    override suspend fun saveSettings(settings: AppSettings): Result<Unit> {
        beforeSaveSettings?.invoke()
        saveSettingsCallCount++
        this.settings = settings
        return Result.success(Unit)
    }

    override fun close() {
        closeCallCount++
    }
}
