package com.rtapps.bulbous.network

import com.rtapps.bulbous.util.AppLogger
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Desktop (JVM) implementation of WifiManager.
 * Primarily supports Windows via 'netsh wlan show interfaces'.
 */
actual class WifiManager {
    private val logger = AppLogger("WifiManager")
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

    private var cachedOutput: String? = null
    private var lastUpdate: Long = 0
    private val CACHE_TTL_MS = 5000L

    private fun getWindowsInfo(key: String): String? {
        val now = System.currentTimeMillis()
        val output = synchronized(this) {
            if (now - lastUpdate > CACHE_TTL_MS || cachedOutput == null) {
                val commandOutput = runCommand("netsh", "wlan", "show", "interfaces")
                cachedOutput = commandOutput
                lastUpdate = now
                commandOutput
            } else {
                cachedOutput
            }
        }

        if (output == null) return null

        output.lineSequence().forEach { line ->
            // Use exact match for SSID to avoid matching BSSID when searching for SSID
            if (key == "SSID") {
                if (line.trim().startsWith("SSID") && !line.contains("BSSID")) {
                    return line.substringAfter(":").trim()
                }
            } else {
                if (line.contains(key)) {
                    return line.substringAfter(":").trim()
                }
            }
        }
        return null
    }

    private fun runCommand(vararg command: String): String? {
        return try {
            val process = ProcessBuilder(*command).start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            reader.readText()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.w("WifiManager", "netsh probe failed: ${e.message}")
            null
        }
    }
}
