package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import kotlinx.serialization.Serializable

/**
 * Platform-agnostic storage for known WiZ bulbs.
 * Persists bulb configurations (IP, MAC, alias) across app restarts.
 */
expect class BulbStorage {
    constructor()
    
    /**
     * Load all previously known bulbs from storage.
     */
    suspend fun loadBulbs(): List<WizBulb>
    
    /**
     * Save the current list of bulbs to storage.
     */
    suspend fun saveBulbs(bulbs: List<WizBulb>)
    
    /**
     * Clear all stored bulbs.
     */
    suspend fun clearBulbs()

    /**
     * Load app settings from storage.
     */
    suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings

    /**
     * Save app settings to storage.
     */
    suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings)
}

/**
 * Simple data class for persisting bulb info.
 * Stores all essential bulb state so it can be restored across app restarts.
 */
@Serializable
data class StoredBulbData(
    val ip: String,
    val mac: String,
    val alias: String = "",
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val cctRange: List<Int>? = null,
    val moduleName: String? = null,
    val isOnline: Boolean = false,
    val homeId: String = "default",
    val iconType: BulbIconType = BulbIconType.STANDARD,
    /**
     * Schema note (ticket #4, 2026-10-14): added `isHidden`. Additive only — the default keeps
     * pre-existing bulbs.json / SharedPreferences payloads (which have no such key) decodable,
     * and no existing key was renamed or repurposed.
     */
    val isHidden: Boolean = false
)



