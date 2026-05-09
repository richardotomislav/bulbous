package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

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
    var alias: String = "",
    val cctRange: List<Int>? = null,
    val moduleName: String? = null,
    val homeId: String = "default",
    var hasRgb: Boolean? = null,
    var hasTemp: Boolean? = null,
    @Transient var isOnline: Boolean = false
) {
    /**
     * Returns a display name: user alias if set, otherwise the MAC address.
     */
    val displayName: String
        get() = alias.ifBlank { moduleName ?: mac }

    /**
     * Returns the current light mode description.
     */
    val modeDescription: String
        get() = when {
            !isOnline -> "Offline"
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
        get() = hasRgb ?: moduleName?.contains("RGB", ignoreCase = true) ?: (r != null && g != null && b != null)

    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = hasTemp ?: moduleName?.let { it.contains("RGB", true) || it.contains("TW", true) } ?: (cctRange != null && cctRange.size >= 2)

    /**
     * Get the minimum temperature supported by this bulb.
     */
    val minTemp: Int
        get() = if (supportsTemp && !cctRange.isNullOrEmpty()) cctRange[0] else 2700

    /**
     * Get the maximum temperature supported by this bulb.
     */
    val maxTemp: Int
        get() = if (supportsTemp && !cctRange.isNullOrEmpty()) {
            if (cctRange.size > 2) cctRange[2] else cctRange.last()
        } else 6500

    companion object {
        /**
         * Validates a MAC address string.
         * Format: AA:BB:CC:DD:EE:FF or AABBCCDDEEFF (case-insensitive)
         */
        fun isValidMac(mac: String): Boolean {
            val macRegex = Regex("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$|^([0-9A-Fa-f]{12})$")
            return mac.isNotBlank() && macRegex.matches(mac)
        }

        /**
         * Validates an IPv4 address string.
         */
        fun isValidIp(ip: String): Boolean {
            val parts = ip.split(".")
            if (parts.size != 4) return false
            return parts.all { part ->
                try {
                    val num = part.toInt()
                    num in 0..255
                } catch (e: NumberFormatException) {
                    false
                }
            }
        }
    }
}

enum class SignalStrength {
    EXCELLENT, GOOD, FAIR, WEAK
}



