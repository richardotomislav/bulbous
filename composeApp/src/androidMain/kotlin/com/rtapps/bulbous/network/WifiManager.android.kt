package com.rtapps.bulbous.network

import android.content.Context
import android.net.wifi.WifiManager as AndroidWifiManager
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Android implementation of WifiManager.
 * Note: Requires ACCESS_FINE_LOCATION and GPS enabled to return BSSID on Android 10+.
 */
actual class WifiManager : KoinComponent {
    private val context: Context by inject()
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as AndroidWifiManager

    actual fun getCurrentBSSID(): String? {
        return try {
            val info = wifiManager.connectionInfo
            if (info != null && info.bssid != null && info.bssid != "00:00:00:00:00:00") {
                info.bssid
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    actual fun getCurrentSSID(): String? {
        return try {
            val info = wifiManager.connectionInfo
            if (info != null && info.ssid != null && info.ssid != "<unknown ssid>") {
                // Android returns SSID wrapped in quotes
                info.ssid.removePrefix("\"").removeSuffix("\"")
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}
