package com.rtapps.bulbous.model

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
    val params: JsonObject = kotlinx.serialization.json.buildJsonObject {}
)

/**
 * A response received from a WiZ bulb.
 */
@Serializable
data class WizResponse(
    val method: String,
    val id: Int? = null,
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
 * Night Light (sceneId=14): Minimal energy night mode.
 * Dim to Warm (sceneId=40): Automatically adjusts color temperature with brightness,
 *   simulating incandescent dimming behavior (warmer at lower brightness).
 */
enum class WizScene(val id: Int, val displayName: String) {
    NIGHT_LIGHT(14, "Night Light"),
    DIM_TO_WARM(40, "Dim to Warm");

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: Int): WizScene? = byId[id]
        /** Scenes available for user selection. */
        val selectable: List<WizScene> = entries.toList()
        
        /** The Night Light scene ID */
        const val NIGHT_LIGHT_ID = 14
        
        /** The Dim to Warm scene ID */
        const val DIM_TO_WARM_ID = 40
        
        /** Check if a scene ID is Night Light */
        fun isNightLight(sceneId: Int): Boolean = sceneId == NIGHT_LIGHT_ID
        
        /** Check if a scene ID is Dim to Warm */
        fun isDimToWarm(sceneId: Int): Boolean = sceneId == DIM_TO_WARM_ID
    }
}




