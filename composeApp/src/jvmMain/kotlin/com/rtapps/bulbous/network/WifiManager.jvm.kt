package com.rtapps.bulbous.network

import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Desktop (JVM) implementation of WifiManager.
 * Primarily supports Windows via 'netsh wlan show interfaces'.
 */
actual class WifiManager {
    actual fun getCurrentBSSID(): String? {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> getWindowsInfo("BSSID")
            else -> null // TODO: Support Linux/Mac if needed
        }
    }

    actual fun getCurrentSSID(): String? {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> getWindowsInfo("SSID")
            else -> null // TODO: Support Linux/Mac if needed
        }
    }

    private fun getWindowsInfo(key: String): String? {
        return try {
            val process = ProcessBuilder("netsh", "wlan", "show", "interfaces").start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                // Use exact match for SSID to avoid matching BSSID when searching for SSID
                if (key == "SSID") {
                    if (line?.trim()?.startsWith("SSID") == true && !line!!.contains("BSSID")) {
                        return line?.substringAfter(":")?.trim()
                    }
                } else {
                    if (line?.contains(key) == true) {
                        return line?.substringAfter(":")?.trim()
                    }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}
