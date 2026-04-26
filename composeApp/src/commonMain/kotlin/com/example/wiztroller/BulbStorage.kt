package com.example.wiztroller

import com.example.wiztroller.model.WizBulb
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
}

/**
 * Simple data class for persisting bulb info.
 */
@Serializable
data class StoredBulbData(
    val ip: String,
    val mac: String,
    val alias: String = ""
)
