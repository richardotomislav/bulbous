package com.example.wiztroller.model

/**
 * WiZ protocol constants.
 * Optimized for fast discovery and refresh.
 */
object WizConstants {
    const val COMMAND_PORT = 38899
    const val HEARTBEAT_PORT = 38900
    const val BROADCAST_ADDRESS = "255.255.255.255"
    
    // Discovery: Use aggressive short timeout for fast start
    // Most bulbs respond within 500-1000ms on a good LAN
    const val DISCOVERY_TIMEOUT_MS = 1500L  // Reduced from 5000 for faster startup
    
    // Command timeout: 1000ms for LAN operations (bulbs typically respond in <500ms)
    const val COMMAND_TIMEOUT_MS = 1000L  // Reduced from 2000 for faster refresh
    
    // Subnet scan: Very short timeout, no retries
    const val SCAN_TIMEOUT_MS = 300L  // Reduced from 500 for faster subnet scan
    
    // Retry logic: 2 retries max with 200ms delay = 400ms additional wait worst case
    const val MAX_RETRIES = 2  // Reduced from 3
    const val RETRY_DELAY_MS = 200L  // Reduced from 500
    
    const val MIN_DIMMING = 10
    const val MAX_DIMMING = 100
    const val MIN_TEMP = 2200
    const val MAX_TEMP = 6500
    const val SLIDER_THROTTLE_MS = 100L
}
