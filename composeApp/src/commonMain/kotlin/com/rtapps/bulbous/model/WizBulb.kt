package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import androidx.compose.runtime.Immutable

/**
 * Represents a discovered WiZ smart bulb on the local network.
 * Keyed by MAC address (unique per bulb, stable across IP changes).
 */
@Serializable
@Immutable
data class WizBulb(
    val ip: String,
    val mac: String,
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val rssi: Int = 0,
    val speed: Int? = null,
    val alias: String = "",
    val cctRange: List<Int>? = null,
    val moduleName: String? = null,
    val homeId: String = "default",
    val hasRgb: Boolean? = null,
    val hasTemp: Boolean? = null,
    val iconType: BulbIconType = BulbIconType.STANDARD,
    @Transient val isOnline: Boolean = false,
    val isHidden: Boolean = false
) {
    /**
     * Returns a display name: user alias if set, otherwise the MAC address.
     */
    val displayName: String
        get() = alias.ifBlank { moduleName ?: mac }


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

    /**
     * Whether this entity is a Room's virtual bulb rather than a physical device.
     * Rooms are keyed by a synthetic MAC of the form "room_[timestamp]" (see [Room.id]).
     * Single source of truth for the "is this a Room" check — do not re-derive via
     * `mac.startsWith(...)` at call sites.
     */
    val isRoom: Boolean
        get() = isRoomId(mac)

    companion object {
        /**
         * Prefix of a Room's synthetic MAC (e.g. "room_1699999999999").
         * Single definition — Room construction and [isRoomId] both reference this constant.
         */
        const val ROOM_MAC_PREFIX = "room_"

        /** Whether [mac] is a Room's synthetic id rather than a physical device MAC. */
        fun isRoomId(mac: String): Boolean = mac.startsWith(ROOM_MAC_PREFIX)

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

/** Physical (non-Room) bulbs only. */
fun List<WizBulb>.physical(): List<WizBulb> = filter { !it.isRoom }

/** Virtual Room bulbs only. */
fun List<WizBulb>.rooms(): List<WizBulb> = filter { it.isRoom }

enum class SignalStrength {
    EXCELLENT, GOOD, FAIR, WEAK
}

enum class BulbIconType {
    STANDARD, CEILING, FLOOR, DESK, WALL, STRIP
}



