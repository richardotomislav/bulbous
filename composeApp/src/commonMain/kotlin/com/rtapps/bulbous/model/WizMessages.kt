package com.rtapps.bulbous.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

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
 * Parse error from WizResponse if present. Tolerant like the rest of the response parsing: a
 * missing/`null`/non-numeric `code` is "no known error code", never a throw.
 */
fun WizResponse.getError(): WizErrorCode? {
    val errorObj = this.error ?: return null
    val code = (errorObj["code"] as? JsonPrimitive)?.intOrNull ?: return null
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

/**
 * Category buckets for the scene tile grid, in display order.
 */
enum class SceneCategory {
    WHITES,
    MOODS,
    COLORS,
    SEASONAL,
    FUNCTIONAL
}

/**
 * Presentation metadata for a scene: display category plus the muted 2-stop
 * gradient pair (~<=25% saturation, mid luminance) derived from the scene's
 * character so tile labels stay legible in both themes.
 *
 * The gradient Color values are scene-specific DATA, kept in this table beside
 * the [WizScene] definitions per the design-token rule's data-table exception
 * (UI files consume only theme tokens).
 */
data class SceneStyle(
    val sceneId: Int,
    val category: SceneCategory,
    val gradientStart: Color,
    val gradientEnd: Color
)

/**
 * Style table covering every [WizScene] id (none dropped); scenes without an
 * obvious category land in [SceneCategory.MOODS].
 */
val SceneStyles: Map<Int, SceneStyle> = listOf(
    SceneStyle(WizScene.OCEAN.id, SceneCategory.COLORS, Color(0xFF6E93AD), Color(0xFF54788F)),
    SceneStyle(WizScene.ROMANCE.id, SceneCategory.MOODS, Color(0xFFB08794), Color(0xFF95697A)),
    SceneStyle(WizScene.SUNSET.id, SceneCategory.MOODS, Color(0xFFB58A72), Color(0xFF8F6B80)),
    SceneStyle(WizScene.PARTY.id, SceneCategory.COLORS, Color(0xFF9B7BA8), Color(0xFF7A5E8C)),
    SceneStyle(WizScene.FIREPLACE.id, SceneCategory.MOODS, Color(0xFFB07D62), Color(0xFF94604A)),
    SceneStyle(WizScene.COZY.id, SceneCategory.MOODS, Color(0xFFB09578), Color(0xFF93785C)),
    SceneStyle(WizScene.FOREST.id, SceneCategory.COLORS, Color(0xFF7A9678), Color(0xFF5E7A5E)),
    SceneStyle(WizScene.PASTEL_COLORS.id, SceneCategory.COLORS, Color(0xFFA795A8), Color(0xFF8A98A8)),
    SceneStyle(WizScene.WAKE_UP.id, SceneCategory.FUNCTIONAL, Color(0xFFB0A078), Color(0xFF94865E)),
    SceneStyle(WizScene.BEDTIME.id, SceneCategory.MOODS, Color(0xFF6E7A99), Color(0xFF565E80)),
    SceneStyle(WizScene.WARM_WHITE.id, SceneCategory.WHITES, Color(0xFFB4A48A), Color(0xFF988A70)),
    SceneStyle(WizScene.DAYLIGHT.id, SceneCategory.WHITES, Color(0xFFA9ADB3), Color(0xFF8C9197)),
    SceneStyle(WizScene.COOL_WHITE.id, SceneCategory.WHITES, Color(0xFF97A5B3), Color(0xFF7B8B9B)),
    SceneStyle(WizScene.NIGHT_LIGHT.id, SceneCategory.FUNCTIONAL, Color(0xFF8A7A66), Color(0xFF6E604E)),
    SceneStyle(WizScene.PLANT_GROWTH.id, SceneCategory.FUNCTIONAL, Color(0xFF7E9C7E), Color(0xFF60805E)),
    SceneStyle(WizScene.SPRING.id, SceneCategory.SEASONAL, Color(0xFF8FA87E), Color(0xFFA88E98)),
    SceneStyle(WizScene.SUMMER.id, SceneCategory.SEASONAL, Color(0xFFB0A470), Color(0xFF7C9C9C)),
    SceneStyle(WizScene.FALL.id, SceneCategory.SEASONAL, Color(0xFFAD8760), Color(0xFF8A6A50)),
    SceneStyle(WizScene.DEEP_DIVE.id, SceneCategory.COLORS, Color(0xFF5C7C96), Color(0xFF44607A)),
    SceneStyle(WizScene.JUNGLE.id, SceneCategory.COLORS, Color(0xFF6E8E6A), Color(0xFF52724E)),
    SceneStyle(WizScene.MOJITO.id, SceneCategory.COLORS, Color(0xFF8AA88E), Color(0xFF6C9070)),
    SceneStyle(WizScene.CLUB.id, SceneCategory.COLORS, Color(0xFF8578A0), Color(0xFF685C85)),
    SceneStyle(WizScene.CHRISTMAS.id, SceneCategory.SEASONAL, Color(0xFFA0706A), Color(0xFF6C8A6C)),
    SceneStyle(WizScene.HALLOWEEN.id, SceneCategory.SEASONAL, Color(0xFFB08560), Color(0xFF7A688C)),
    SceneStyle(WizScene.CANDLELIGHT.id, SceneCategory.MOODS, Color(0xFFB39B72), Color(0xFF967C58)),
    SceneStyle(WizScene.GOLDEN_WHITE.id, SceneCategory.WHITES, Color(0xFFB4A582), Color(0xFF988968)),
    SceneStyle(WizScene.PULSE.id, SceneCategory.COLORS, Color(0xFFA87878), Color(0xFF7888A8)),
    SceneStyle(WizScene.STEAMPUNK.id, SceneCategory.MOODS, Color(0xFF9C8874), Color(0xFF7A6C5C)),
    SceneStyle(WizScene.DIWALI.id, SceneCategory.SEASONAL, Color(0xFFB39568), Color(0xFFA0708C)),
    SceneStyle(WizScene.WHITE_AMBIANCE.id, SceneCategory.WHITES, Color(0xFFB0A896), Color(0xFF93907F)),
    SceneStyle(WizScene.RHYTHM.id, SceneCategory.COLORS, Color(0xFF8E7E9E), Color(0xFF6A7E96)),
    SceneStyle(WizScene.STROBOSCOPE.id, SceneCategory.COLORS, Color(0xFF9098A0), Color(0xFF6E7680)),
    SceneStyle(WizScene.ALARM.id, SceneCategory.FUNCTIONAL, Color(0xFFAD7470), Color(0xFF8F5652)),
    SceneStyle(WizScene.FOCUS.id, SceneCategory.FUNCTIONAL, Color(0xFF7E96A8), Color(0xFF62798C)),
    SceneStyle(WizScene.RELAX.id, SceneCategory.MOODS, Color(0xFFA8927C), Color(0xFF8C7862)),
    SceneStyle(WizScene.DIM_TO_WARM.id, SceneCategory.FUNCTIONAL, Color(0xFFB08C6A), Color(0xFF926E50))
).associateBy { it.sceneId }





