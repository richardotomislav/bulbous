package com.example.wiztroller

import com.example.wiztroller.model.WizBulb
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import java.util.prefs.Preferences

/**
 * Desktop/JVM implementation of BulbStorage using java.util.prefs.Preferences.
 */
actual class BulbStorage actual constructor() {
    
    companion object {
        private const val PREFS_NODE = "wiz_bulb_controller"
        private const val KEY_BULBS = "stored_bulbs_json"
        private val json = Json { 
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
    
    private val prefs: Preferences by lazy {
        Preferences.userRoot().node(PREFS_NODE)
    }
    
    actual suspend fun loadBulbs(): List<WizBulb> {
        val jsonString = prefs.get(KEY_BULBS, "") ?: return emptyList()
        return try {
            val storedBulbs = json.decodeFromString<List<StoredBulbData>>(jsonString)
            storedBulbs.map { stored ->
                WizBulb(
                    ip = stored.ip,
                    mac = stored.mac,
                    alias = stored.alias,
                    state = stored.state,
                    dimming = stored.dimming,
                    sceneId = stored.sceneId,
                    temp = stored.temp,
                    r = stored.r,
                    g = stored.g,
                    b = stored.b,
                    rssi = 0
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    actual suspend fun saveBulbs(bulbs: List<WizBulb>) {
        val storedBulbs = bulbs.map { bulb ->
            StoredBulbData(
                ip = bulb.ip,
                mac = bulb.mac,
                alias = bulb.alias,
                state = bulb.state,
                dimming = bulb.dimming,
                sceneId = bulb.sceneId,
                temp = bulb.temp,
                r = bulb.r,
                g = bulb.g,
                b = bulb.b
            )
        }
        val jsonString = json.encodeToString(storedBulbs)
        prefs.put(KEY_BULBS, jsonString)
        try {
            prefs.flush()
        } catch (e: Exception) {
            // Ignore flush errors
        }
    }
    
    actual suspend fun clearBulbs() {
        prefs.remove(KEY_BULBS)
        try {
            prefs.flush()
        } catch (e: Exception) {
            // Ignore
        }
    }
}
