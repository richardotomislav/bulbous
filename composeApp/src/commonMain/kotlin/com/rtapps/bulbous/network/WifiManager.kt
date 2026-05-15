package com.rtapps.bulbous.network

/**
 * Platform-specific manager for Wi-Fi related operations.
 */
expect class WifiManager() {
    /**
     * Get the BSSID of the current Wi-Fi connection.
     * Returns null if not connected to Wi-Fi or if permission is denied.
     */
    fun getCurrentBSSID(): String?

    /**
     * Get the SSID (name) of the current Wi-Fi connection.
     * Returns null if not connected to Wi-Fi or if permission is denied.
     */
    fun getCurrentSSID(): String?
}
