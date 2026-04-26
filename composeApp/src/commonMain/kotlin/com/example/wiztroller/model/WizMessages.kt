package com.example.wiztroller.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A command sent to a WiZ bulb over UDP.
 */
@Serializable
data class WizRequest(
    val method: String,
    val id: Int? = null,
    val params: JsonObject? = null
)

/**
 * A response received from a WiZ bulb.
 */
@Serializable
data class WizResponse(
    val method: String,
    val env: String? = null,
    val result: JsonObject? = null,
    val error: JsonObject? = null
)

/**
 * Known WiZ scene IDs with human-readable names.
 * Simplified to only Night Light (sceneId=10) as requested.
 */
enum class WizScene(val id: Int, val displayName: String) {
    NIGHT_LIGHT(10, "Night Light");

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: Int): WizScene? = byId[id]

        /** Only Night Light scene is available as requested. */
        val selectable: List<WizScene> = entries.toList()
        
        /** The Night Light scene ID */
        const val NIGHT_LIGHT_ID = 10
        
        /** Check if a scene ID is Night Light */
        fun isNightLight(sceneId: Int): Boolean = sceneId == NIGHT_LIGHT_ID
    }
}

/** WiZ protocol constants. */
object WizConstants {
    const val COMMAND_PORT = 38899
    const val HEARTBEAT_PORT = 38900
    const val BROADCAST_ADDRESS = "255.255.255.255"
    const val DISCOVERY_TIMEOUT_MS = 5000L  // Increased from 3000 to 5000 for better reliability
    const val COMMAND_TIMEOUT_MS = 2000L
    const val SCAN_TIMEOUT_MS = 500L  // Short timeout for subnet scanning (single attempt)
    const val MAX_RETRIES = 3
    const val RETRY_DELAY_MS = 500L
    const val MIN_DIMMING = 10
    const val MAX_DIMMING = 100
    const val MIN_TEMP = 2200
    const val MAX_TEMP = 6500
    const val SLIDER_THROTTLE_MS = 100L
}
