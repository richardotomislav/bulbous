package com.rtapps.bulbous.protocol.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizResponse
import kotlinx.serialization.json.JsonObject

/**
 * Core interface for WiZ protocol operations.
 * Defines the basic contract for communicating with WiZ bulbs.
 */
interface BulbousProtocolCore {
    /**
     * Send a raw command to a bulb.
     * 
     * @param ip IP address of the bulb
     * @param method WiZ method to call
     * @param params Parameters for the method
     * @return Result containing the response or error
     */
    suspend fun sendCommand(ip: String, method: String, params: JsonObject? = null): Result<WizResponse>
    
    /**
     * Send a command to a bulb with a single attempt (no retries).
     * 
     * @param ip IP address of the bulb
     * @param method WiZ method to call
     * @param params Parameters for the method
     * @return Result containing the response or error
     */
    suspend fun sendCommandSingleShot(ip: String, method: String, params: JsonObject? = null): Result<WizResponse>
    
    /**
     * Discover bulbs on the local network.
     * 
     * @return Result containing list of discovered bulbs or error
     */
    suspend fun discover(): Result<List<WizBulb>>
    
    /**
     * Discover a specific bulb by its MAC address.
     * 
     * @param mac MAC address of the bulb to discover
     * @return Result containing the discovered bulb or error
     */
    suspend fun discoverByMac(mac: String): Result<WizBulb>
    
    /**
     * Refresh the state of a bulb.
     * 
     * @param ip IP address of the bulb
     * @param mac MAC address of the bulb (for validation)
     * @return Result containing the updated bulb state or error
     */
    suspend fun refreshBulb(ip: String, mac: String, fetchCapabilities: Boolean = true): Result<WizBulb>
    
    /**
     * Get the pilot (state) of a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing the response or error
     */
    suspend fun getPilot(ip: String): Result<WizResponse>
    
    /**
     * Get the system configuration of a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing the response or error
     */
    suspend fun getSystemConfig(ip: String): Result<WizResponse>
    
    /**
     * Get the device information of a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing the response or error
     */
    suspend fun getDevInfo(ip: String): Result<WizResponse>
    
    /**
     * Get the user configuration of a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing the response or error
     */
    suspend fun getUserConfig(ip: String): Result<WizResponse>
    
    /**
     * Get the model configuration of a bulb.
     * 
     * @param ip IP address of the bulb
     * @return Result containing the response or error
     */
    suspend fun getModelConfig(ip: String): Result<WizResponse>
    
    /**
     * Reset the rate limiter for all bulbs.
     * Should be called before global operations to avoid rate limiting.
     */
    suspend fun resetRateLimiter()
    
    /**
     * Close the protocol and release all resources.
     * Should be called when the protocol is no longer needed.
     */
    fun close()
}



