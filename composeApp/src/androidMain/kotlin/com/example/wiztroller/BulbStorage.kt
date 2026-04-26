package com.example.wiztroller

import android.content.Context
import android.content.SharedPreferences
import com.example.wiztroller.model.WizBulb
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

/**
 * Android implementation of BulbStorage using SharedPreferences.
 * Must be initialized with a Context via setContext() before use.
 */
actual class BulbStorage actual constructor() {
    
    companion object {
        private const val PREFS_NAME = "WizBulbPrefs"
        private const val KEY_BULBS = "stored_bulbs_json"
        private val json = Json { 
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
    
    private var context: Context? = null
    
    private val prefs: SharedPreferences? by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    
    fun setContext(ctx: Context) {
        context = ctx
    }
    
    actual suspend fun loadBulbs(): List<WizBulb> {
        val prefs = prefs ?: return emptyList()
        val jsonString = prefs.getString(KEY_BULBS, "") ?: return emptyList()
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
                    rssi = 0,
                    cctRange = stored.cctRange
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    actual suspend fun saveBulbs(bulbs: List<WizBulb>) {
        val prefs = prefs ?: return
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
                b = bulb.b,
                cctRange = bulb.cctRange
            )
        }
        val jsonString = json.encodeToString(storedBulbs)
        prefs.edit().putString(KEY_BULBS, jsonString).apply()
    }
    
    actual suspend fun clearBulbs() {
        val prefs = prefs ?: return
        prefs.edit().remove(KEY_BULBS).apply()
    }
}
