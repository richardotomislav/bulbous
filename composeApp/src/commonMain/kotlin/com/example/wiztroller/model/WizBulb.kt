package com.example.wiztroller.model

import kotlinx.serialization.Serializable

/**
 * Represents a discovered WiZ smart bulb on the local network.
 * Keyed by MAC address (unique per bulb, stable across IP changes).
 */
@Serializable
data class WizBulb(
    val ip: String,
    val mac: String,
    var state: Boolean = false,
    var dimming: Int = 100,
    var sceneId: Int = 0,
    var temp: Int? = null,
    var r: Int? = null,
    var g: Int? = null,
    var b: Int? = null,
    var rssi: Int = 0,
    var speed: Int? = null,
    var alias: String = ""
) {
    /**
     * Returns a display name: user alias if set, otherwise the MAC address.
     */
    val displayName: String
        get() = alias.ifBlank { mac }

    /**
     * Returns the current light mode description.
     */
    val modeDescription: String
        get() = when {
            !state -> "Off"
            sceneId > 0 -> WizScene.fromId(sceneId)?.displayName ?: "Scene $sceneId"
            r != null && g != null && b != null -> "RGB ($r, $g, $b)"
            temp != null -> "${temp}K"
            else -> "On"
        }

    /**
     * Signal strength category based on RSSI.
     */
    val signalStrength: SignalStrength
        get() = when {
            rssi >= -50 -> SignalStrength.EXCELLENT
            rssi >= -60 -> SignalStrength.GOOD
            rssi >= -70 -> SignalStrength.FAIR
            else -> SignalStrength.WEAK
        }

    /**
     * Check if this bulb supports RGB color.
     */
    val supportsRgb: Boolean
        get() = r != null && g != null && b != null

    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = temp != null

    /**
     * Get the minimum temperature supported by this bulb.
     * Default to 2700K for cool-to-warm bulbs.
     */
    val minTemp: Int
        get() = 2700

    /**
     * Get the maximum temperature supported by this bulb.
     * Default to 6500K for cool-to-warm bulbs.
     */
    val maxTemp: Int
        get() = 6500
}

enum class SignalStrength {
    EXCELLENT, GOOD, FAIR, WEAK
}
