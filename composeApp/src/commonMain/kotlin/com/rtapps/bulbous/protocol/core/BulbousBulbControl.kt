package com.rtapps.bulbous.protocol.core

import com.rtapps.bulbous.model.WizError

/**
 * Interface for controlling WiZ bulbs.
 * Provides high-level operations for bulb control.
 */
interface WizBulbControl {
    /**
     * Turn on a bulb.
     * 
     * @param ip IP address of the bulb
     * @param dimming Brightness level (10-100)
     * @return Result containing success status or error
     */
    suspend fun turnOn(ip: String, dimming: Int = 100): Result<Boolean>
    
    /**
     * Turn off a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing success status or error
     */
    suspend fun turnOff(ip: String): Result<Boolean>
    
    /**
     * Set the brightness of a bulb.
     * 
     * @param ip IP address of the bulb
     * @param dimming Brightness level (10-100)
     * @return Result containing success status or error
     */
    suspend fun setBrightness(ip: String, dimming: Int): Result<Boolean>
    
    /**
     * Set the color temperature of a bulb.
     * 
     * @param ip IP address of the bulb
     * @param temp Color temperature in Kelvin — the bulb's own reported window (callers that know
     *   the bulb clamp into it; 2200-6500 when it reports none)
     * @param dimming Brightness level (10-100)
     * @return Result containing success status or error
     */
    suspend fun setTemperature(ip: String, temp: Int, dimming: Int = 100): Result<Boolean>
    
    /**
     * Set the RGB color of a bulb.
     * 
     * @param ip IP address of the bulb
     * @param r Red component (0-255)
     * @param g Green component (0-255)
     * @param b Blue component (0-255)
     * @param dimming Brightness level (10-100)
     * @return Result containing success status or error
     */
    suspend fun setColor(ip: String, r: Int, g: Int, b: Int, dimming: Int = 100): Result<Boolean>
    
    /**
     * Set a scene on a bulb.
     * 
     * @param ip IP address of the bulb
     * @param sceneId ID of the scene to set
     * @return Result containing success status or error
     */
    suspend fun setScene(ip: String, sceneId: Int): Result<Boolean>
    
    /**
     * Re-activate the bulb's own manufacturer Rhythm preset.
     *
     * A bare `state: true` write on purpose: the bulb resumes its preset ONLY when the write
     * carries no mode, no brightness and no temperature, which is why this cannot be [turnOn] —
     * its dimming would suppress the preset instead of re-activating it.
     *
     * @param ip IP address of the bulb
     * @return Result containing success status or error
     */
    suspend fun reactivateRhythm(ip: String): Result<Boolean>

    /**
     * Send a pulse effect to a bulb.
     * 
     * @param ip IP address of the bulb
     * @param delta Change in brightness
     * @param duration Duration of the pulse in milliseconds
     * @return Result containing success status or error
     */
    suspend fun pulse(ip: String, delta: Int, duration: Int): Result<Boolean>
    
    /**
     * Reboot a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing success status or error
     */
    suspend fun reboot(ip: String): Result<Boolean>
    
    /**
     * Factory reset a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing success status or error
     */
    suspend fun reset(ip: String): Result<Boolean>
}



