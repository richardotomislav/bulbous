package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * Represents a "Home" location that organizes bulbs.
 * Each home groups bulbs that belong to the same physical location / Wi-Fi network.
 *
 * @param id Unique identifier for the home.
 * @param name Human-readable name (e.g., "Main House", "Summer House").
 * @param bssid Optional Wi-Fi BSSID for automatic home detection.
 */
@Serializable
data class WizHome(
    val id: String,
    val name: String,
    val bssid: String? = null,
    val ssid: String? = null,
    val customOrder: List<String> = emptyList()
) {
    companion object {
        /** The default home that all bulbs belong to when no home is configured. */
        val DEFAULT = WizHome(id = "default", name = "My Home")
    }
}
