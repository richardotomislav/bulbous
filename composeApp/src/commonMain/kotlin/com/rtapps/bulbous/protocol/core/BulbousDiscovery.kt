package com.rtapps.bulbous.protocol.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError

/**
 * Interface for discovering WiZ bulbs on the network.
 */
interface WizDiscovery {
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
     * Scan a specific subnet for bulbs.
     * 
     * @param subnet Subnet to scan (e.g., "192.168.1")
     * @return List of discovered bulbs
     */
    suspend fun scanSubnet(subnet: String): List<WizBulb>

    /**
     * Scan a specific subnet for bulbs with progress reporting.
     *
     * @param subnet Subnet to scan (e.g., "192.168.1")
     * @param onProgress Callback with (currentIp, foundBulb)
     * @return List of discovered bulbs
     */
    suspend fun scanSubnet(subnet: String, onProgress: (String, WizBulb?) -> Unit): List<WizBulb>
    
    /**
     * Register for heartbeat packets from bulbs.
     * 
     * @param ip Local IP address
     * @param mac Local MAC address
     * @return Result containing success status or error
     */
    suspend fun registerForHeartbeats(ip: String, mac: String): Result<Boolean>
    
    /**
     * Unregister from heartbeat packets.
     * 
     * @param ip Local IP address
     * @param mac Local MAC address
     * @return Result containing success status or error
     */
    suspend fun unregisterFromHeartbeats(ip: String, mac: String): Result<Boolean>
}



