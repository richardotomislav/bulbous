package com.rtapps.bulbous.repository.core

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.util.AppLogger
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
        private const val KEY_SETTINGS = "app_settings_json"
        private val json = Json { 
            ignoreUnknownKeys = true
            isLenient = true
        }
    }

    private val logger = AppLogger("BulbStorage")
    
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
                    cctRange = stored.cctRange,
                    moduleName = stored.moduleName,
                    isOnline = stored.isOnline,
                    homeId = stored.homeId,
                    iconType = stored.iconType,
                    isHidden = stored.isHidden
                )
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "BulbStorage",
                "Failed to read stored bulbs; starting empty",
                context = mapOf("key" to KEY_BULBS),
                throwable = e
            )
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
                cctRange = bulb.cctRange,
                moduleName = bulb.moduleName,
                isOnline = bulb.isOnline,
                homeId = bulb.homeId,
                iconType = bulb.iconType,
                isHidden = bulb.isHidden
            )
        }
        try {
            val jsonString = json.encodeToString(storedBulbs)
            prefs.edit { putString(KEY_BULBS, jsonString) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "BulbStorage",
                "Failed to save bulbs to SharedPreferences",
                context = mapOf("key" to KEY_BULBS, "bulbCount" to bulbs.size),
                throwable = e
            )
        }
    }
    
    actual suspend fun clearBulbs() {
        val prefs = prefs ?: return
        prefs.edit { remove(KEY_BULBS) }
    }

    actual suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings {
        val prefs = prefs ?: return com.rtapps.bulbous.model.AppSettings()
        val jsonString = prefs.getString(KEY_SETTINGS, "") ?: ""
        return try {
            if (jsonString.isNotEmpty()) {
                json.decodeFromString(jsonString)
            } else {
                com.rtapps.bulbous.model.AppSettings()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "BulbStorage",
                "Failed to read stored settings; using defaults",
                context = mapOf("key" to KEY_SETTINGS),
                throwable = e
            )
            com.rtapps.bulbous.model.AppSettings()
        }
    }

    actual suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings) {
        val prefs = prefs ?: return
        try {
            val jsonString = json.encodeToString(settings)
            prefs.edit { putString(KEY_SETTINGS, jsonString) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "BulbStorage",
                "Failed to save settings to SharedPreferences",
                context = mapOf("key" to KEY_SETTINGS),
                throwable = e
            )
        }
    }
}



