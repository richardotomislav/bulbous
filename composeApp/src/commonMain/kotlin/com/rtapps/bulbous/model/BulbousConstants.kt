package com.rtapps.bulbous.model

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
    const val GLOBAL_THROTTLE_MS = 100L

    // Mesh network constants
    const val MAX_BULBS_PER_GROUP = 10
    const val AUTO_MESH_GROUP = "auto_mesh"

    // Discovery constants
    const val DISCOVERY_ATTEMPTS = 500
    const val DISCOVERY_TOTAL_TIMEOUT_MS = 10000L
    
    // Network constants
    const val MAX_RETRY_DELAY_MS = 2000L
    const val BACKOFF_MULTIPLIER = 2.0
    
    // Rate limiting constants
    const val RATE_LIMIT_TOKENS = 5
    const val RATE_LIMIT_REFILL_MS = 1000L
    
    // Default values
    const val DEFAULT_DIMMING = 100
    const val DEFAULT_TEMP = 4000
    const val DEFAULT_SCENE_ID = 0
    
    // Error messages
    const val ERROR_RATE_LIMIT_EXCEEDED = "Rate limit exceeded"
    const val ERROR_SOCKET_CLOSED = "Socket is closed"
    const val ERROR_BULB_NOT_FOUND = "Bulb not found"
    const val ERROR_INVALID_PARAMS = "Invalid parameters"
    const val ERROR_COMMAND_TIMEOUT = "Command timed out"
    const val ERROR_COMMAND_FAILED = "Command failed"
    const val ERROR_PARSE_FAILED = "Failed to parse response"
    const val ERROR_DISCOVERY_FAILED = "Discovery failed"
    const val ERROR_OPERATION_FAILED = "Operation failed"
    
    // Log tags
    const val LOG_TAG_PROTOCOL = "BulbousProtocol"
    const val LOG_TAG_REPOSITORY = "BulbRepository"
    const val LOG_TAG_NETWORK = "Network"
    const val LOG_TAG_DISCOVERY = "Discovery"
    const val LOG_TAG_STORAGE = "Storage"
    const val LOG_TAG_UI = "UI"
    
    // Scene IDs
    const val SCENE_OCEAN = 1
    const val SCENE_ROMANCE = 2
    const val SCENE_SUNSET = 3
    const val SCENE_PARTY = 4
    const val SCENE_FIREPLACE = 5
    const val SCENE_COZY = 6
    const val SCENE_FOREST = 7
    const val SCENE_PASTEL = 8
    const val SCENE_WAKE_UP = 9
    const val SCENE_BEDTIME = 10
    const val SCENE_WARM_WHITE = 11
    const val SCENE_DAYLIGHT = 12
    const val SCENE_COOL_WHITE = 13
    const val SCENE_NIGHT_LIGHT = 14
    const val SCENE_PLANT_GROWTH = 15
    const val SCENE_SPRING = 16
    const val SCENE_SUMMER = 17
    const val SCENE_FALL = 18
    const val SCENE_DEEPDIVE = 19
    const val SCENE_JUNGLE = 20
    const val SCENE_MOJITO = 21
    const val SCENE_CLUB = 22
    const val SCENE_CHRISTMAS = 23
    const val SCENE_HALLOWEEN = 24
    const val SCENE_DIM_TO_WARM = 40
    // Default IP addresses
    const val DEFAULT_LOCAL_IP = "192.168.1.1"
    const val DEFAULT_PHONE_MAC = "AAAAAAAAAAAA"
    
    // Buffer sizes
    const val UDP_BUFFER_SIZE = 4096
    
    // Timeouts
    const val SOCKET_TIMEOUT_MS = 5000
    const val HEARTBEAT_INTERVAL_MS = 5000
    const val REFRESH_INTERVAL_MS = 30000
    
    // Retry constants
    const val MAX_DISCOVERY_RETRIES = 3
    const val DISCOVERY_RETRY_DELAY_MS = 1000L
    
    // Validation constants
    const val MIN_RGB_VALUE = 0
    const val MAX_RGB_VALUE = 255
    const val MIN_RSSI = -100
    const val MAX_RSSI = 0
    const val MIN_SPEED = 20
    const val MAX_SPEED = 200
    
    // Default scene mappings
    val DEFAULT_SCENES = mapOf(
        "Ocean" to SCENE_OCEAN,
        "Romance" to SCENE_ROMANCE,
        "Sunset" to SCENE_SUNSET,
        "Party" to SCENE_PARTY,
        "Fireplace" to SCENE_FIREPLACE,
        "Cozy" to SCENE_COZY,
        "Forest" to SCENE_FOREST,
        "Pastel" to SCENE_PASTEL,
        "Wake Up" to SCENE_WAKE_UP,
        "Bedtime" to SCENE_BEDTIME,
        "Warm White" to SCENE_WARM_WHITE,
        "Daylight" to SCENE_DAYLIGHT,
        "Cool White" to SCENE_COOL_WHITE,
        "Night Light" to SCENE_NIGHT_LIGHT,
        "Plant Growth" to SCENE_PLANT_GROWTH
    )
    
    // Default color presets
    val DEFAULT_COLORS = mapOf(
        "red" to mapOf("r" to 255, "g" to 0, "b" to 0),
        "green" to mapOf("r" to 0, "g" to 255, "b" to 0),
        "blue" to mapOf("r" to 0, "g" to 0, "b" to 255),
        "white" to mapOf("r" to 255, "g" to 255, "b" to 255),
        "yellow" to mapOf("r" to 255, "g" to 255, "b" to 0),
        "cyan" to mapOf("r" to 0, "g" to 255, "b" to 255),
        "magenta" to mapOf("r" to 255, "g" to 0, "b" to 255)
    )
    
    // Default temperature presets
    val DEFAULT_TEMPERATURES = mapOf(
        "warm" to 2700,
        "neutral" to 4000,
        "cool" to 6500
    )
}



