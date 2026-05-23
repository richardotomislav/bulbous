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
 * Covers all 35 standard scenes from the WiZ API plus Dim to Warm (40).
 *
 * Night Light (sceneId=14): Minimal energy night mode.
 * Dim to Warm (sceneId=40): Automatically adjusts color temperature with brightness,
 *   simulating incandescent dimming behavior (warmer at lower brightness).
 */
enum class WizScene(val id: Int, val displayName: String) {
    OCEAN(1, "Ocean"),
    ROMANCE(2, "Romance"),
    SUNSET(3, "Sunset"),
    PARTY(4, "Party"),
    FIREPLACE(5, "Fireplace"),
    COZY(6, "Cozy"),
    FOREST(7, "Forest"),
    PASTEL_COLORS(8, "Pastel Colors"),
    WAKE_UP(9, "Wake Up"),
    BEDTIME(10, "Bedtime"),
    WARM_WHITE(11, "Warm White"),
    DAYLIGHT(12, "Daylight"),
    COOL_WHITE(13, "Cool White"),
    NIGHT_LIGHT(14, "Night Light"),
    PLANT_GROWTH(15, "Plant Growth"),
    SPRING(16, "Spring"),
    SUMMER(17, "Summer"),
    FALL(18, "Fall"),
    DEEP_DIVE(19, "Deep Dive"),
    JUNGLE(20, "Jungle"),
    MOJITO(21, "Mojito"),
    CLUB(22, "Club"),
    CHRISTMAS(23, "Christmas"),
    HALLOWEEN(24, "Halloween"),
    CANDLELIGHT(25, "Candlelight"),
    GOLDEN_WHITE(26, "Golden White"),
    PULSE(27, "Pulse"),
    STEAMPUNK(28, "Steampunk"),
    DIWALI(29, "Diwali"),
    WHITE_AMBIANCE(30, "White Ambiance"),
    RHYTHM(31, "Rhythm"),
    STROBOSCOPE(32, "Stroboscope"),
    ALARM(33, "Alarm"),
    FOCUS(34, "Focus"),
    RELAX(35, "Relax"),
    DIM_TO_WARM(40, "Dim to Warm");

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: Int): WizScene? = byId[id]

        /** Returns a display name for any known scene ID, or a generic label for unknown IDs. */
        fun nameForId(id: Int): String = byId[id]?.displayName ?: "Scene $id"

        /** Scenes available for user selection (excludes pure-status scenes like Night Light). */
        val selectable: List<WizScene> = entries.filter { it.id != NIGHT_LIGHT_ID && it.id != DIM_TO_WARM_ID }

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





