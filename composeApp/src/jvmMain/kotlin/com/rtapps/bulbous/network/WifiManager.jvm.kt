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
            os.contains("win") -> getWindowsBSSID()
            else -> null // TODO: Support Linux/Mac if needed
        }
    }

    private fun getWindowsBSSID(): String? {
        return try {
            val process = ProcessBuilder("netsh", "wlan", "show", "interfaces").start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                if (line?.contains("BSSID") == true) {
                    return line?.substringAfter(":")?.trim()
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}
