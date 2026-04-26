package com.example.wiztroller.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive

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
 * WiZ protocol error codes as per AGENTS.md section 3.7
 */
enum class WizErrorCode(val code: Int, val message: String) {
    PARSE_ERROR(-32700, "Parse error - Invalid JSON"),
    INVALID_REQUEST(-32600, "Invalid request"),
    METHOD_NOT_FOUND(-32601, "Method not found"),
    INVALID_PARAMS(-32602, "Invalid parameters"),
    INTERNAL_ERROR(-32603, "Internal error");

    companion object {
        private val byCode = entries.associateBy { it.code }
        fun fromCode(code: Int): WizErrorCode? = byCode[code]
    }
}

/**
 * Parse error from WizResponse if present.
 */
fun WizResponse.getError(): WizErrorCode? {
    val errorObj = this.error ?: return null
    val code = errorObj["code"]?.jsonPrimitive?.int ?: return null
    return WizErrorCode.fromCode(code)
}

/**
 * Check if this response represents an error.
 */
val WizResponse.isError: Boolean
    get() = this.error != null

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
