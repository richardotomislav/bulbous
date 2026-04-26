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
 * Scene availability varies by firmware — these are the common ones.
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
    TRUE_COLORS(13, "True Colors"),
    TV_TIME(14, "TV Time"),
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
    RHYTHM(1000, "Rhythm");

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: Int): WizScene? = byId[id]

        /** All user-selectable scenes (excludes Rhythm which requires special setup). */
        val selectable: List<WizScene> = entries.filter { it != RHYTHM }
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
