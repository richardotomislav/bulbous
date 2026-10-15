package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface for managing bulb state.
 * Handles in-memory state management and updates.
 */
interface BulbStateManager {
    /**
     * Flow of all bulbs in the repository.
     */
    val bulbs: StateFlow<List<WizBulb>>
    
    /**
     * Get a bulb by its MAC address.
     * 
     * @param mac MAC address of the bulb
     * @return Result containing the bulb or error
     */
    suspend fun getBulb(mac: String): Result<WizBulb>
    
    /**
     * Add a bulb to the repository.
     * 
     * @param bulb Bulb to add
     * @return Result indicating success or failure
     */
    suspend fun addBulb(bulb: WizBulb): Result<Unit>
    
    /**
     * Update a bulb in the repository.
     * 
     * @param mac MAC address of the bulb to update
     * @param update Function to apply updates to the bulb
     * @return Result indicating success or failure
     */
    suspend fun updateBulb(mac: String, update: (WizBulb) -> WizBulb): Result<Unit>
    
    /**
     * Remove a bulb from the repository.
     * 
     * @param mac MAC address of the bulb to remove
     * @return Result indicating success or failure
     */
    suspend fun removeBulb(mac: String): Result<Unit>
    
    /**
     * Clear all bulbs from the repository.
     * 
     * @return Result indicating success or failure
     */
    suspend fun clearAllBulbs(): Result<Unit>
    
    /**
     * Refresh the state of a bulb.
     * 
     * @param mac MAC address of the bulb to refresh
     * @return Result indicating success or failure
     */
    suspend fun refreshBulb(mac: String): Result<Unit>
    
    /**
     * Refresh the state of all bulbs.
     * 
     * @return Result indicating success or failure
     */
    suspend fun refreshAllBulbs(): Result<Unit>
    
    /**
     * Toggle a bulb's state.
     * 
     * @param mac MAC address of the bulb to toggle
     * @return Result indicating success or failure
     */
    suspend fun toggleBulb(mac: String): Result<Unit>
    
    /**
     * Set the brightness of a bulb.
     * 
     * @param mac MAC address of the bulb
     * @param dimming Brightness level (10-100)
     * @return Result indicating success or failure
     */
    suspend fun setBrightness(mac: String, dimming: Int): Result<Unit>
    
    /**
     * Set the color temperature of a bulb.
     * 
     * @param mac MAC address of the bulb
     * @param temp Color temperature in Kelvin (2200-6500)
     * @param dimming Brightness level (10-100)
     * @return Result indicating success or failure
     */
    suspend fun setTemperature(mac: String, temp: Int, dimming: Int? = null): Result<Unit>
    
    /**
     * Set the RGB color of a bulb.
     * 
     * @param mac MAC address of the bulb
     * @param r Red component (0-255)
     * @param g Green component (0-255)
     * @param b Blue component (0-255)
     * @param dimming Brightness level (10-100)
     * @return Result indicating success or failure
     */
    suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int? = null): Result<Unit>
    
    /**
     * Set a scene on a bulb.
     * 
     * @param mac MAC address of the bulb
     * @param sceneId ID of the scene to set
     * @return Result indicating success or failure
     */
    suspend fun setScene(mac: String, sceneId: Int): Result<Unit>
    
    /**
     * Turn on a bulb.
     * 
     * @param mac MAC address of the bulb
     * @param dimming Brightness level (10-100)
     * @return Result indicating success or failure
     */
    suspend fun turnOn(mac: String, dimming: Int? = null): Result<Unit>
    
    /**
     * Turn off a bulb.
     * 
     * @param mac MAC address of the bulb
     * @return Result indicating success or failure
     */
    suspend fun turnOff(mac: String): Result<Unit>

    /**
     * Update app-wide settings: [transform] runs against the latest committed settings under the
     * repository's lock, so concurrent writers cannot drop each other's edits. This is the ONLY
     * settings write path — never read `settings.value` and write an absolute snapshot back.
     */
    suspend fun updateSettings(transform: (com.rtapps.bulbous.model.AppSettings) -> com.rtapps.bulbous.model.AppSettings): Result<Unit>

    /**
     * Move a bulb to a different home.
     */
    suspend fun updateBulbHome(mac: String, homeId: String): Result<Unit>

    /**
     * Move all bulbs from one home to another.
     */
    suspend fun moveBulbsFromHome(fromHomeId: String, toHomeId: String): Result<Unit>
}



