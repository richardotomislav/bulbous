package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError

/**
 * Interface for bulb persistence.
 * Handles saving and loading bulbs from storage.
 */
interface BulbPersistence {
    /**
     * Load all bulbs from storage.
     */
    suspend fun loadAllBulbs(): Result<List<WizBulb>>
    
    /**
     * Save a bulb to storage.
     */
    suspend fun saveBulb(bulb: WizBulb): Result<Unit>
    
    /**
     * Save all bulbs to storage.
     */
    suspend fun saveAllBulbs(bulbs: List<WizBulb>): Result<Unit>
    
    /**
     * Remove a bulb from storage.
     */
    suspend fun removeBulb(mac: String): Result<Unit>
    
    /**
     * Clear all bulbs from storage.
     */
    suspend fun clearAllBulbs(): Result<Unit>
    
    /**
     * Get a bulb from storage by its MAC address.
     */
    suspend fun getBulb(mac: String): Result<WizBulb>

    /**
     * Load app settings from storage.
     */
    suspend fun loadSettings(): Result<com.rtapps.bulbous.model.AppSettings>

    /**
     * Save app settings to storage.
     */
    suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings): Result<Unit>

    /**
     * Close the persistence layer and release all resources.
     */
    fun close()
}



