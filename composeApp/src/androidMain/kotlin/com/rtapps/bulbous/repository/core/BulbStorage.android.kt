package com.rtapps.bulbous.repository.core

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.rtapps.bulbous.model.WizBulb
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
                    iconType = stored.iconType
                )
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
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
                iconType = bulb.iconType
            )
        }
        try {
            val jsonString = json.encodeToString(storedBulbs)
            prefs.edit(commit = true) { putString(KEY_BULBS, jsonString) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Log serialization or IO error
        }
    }
    
    actual suspend fun clearBulbs() {
        val prefs = prefs ?: return
        prefs.edit(commit = true) { remove(KEY_BULBS) }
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
            com.rtapps.bulbous.model.AppSettings()
        }
    }

    actual suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings) {
        val prefs = prefs ?: return
        try {
            val jsonString = json.encodeToString(settings)
            prefs.edit(commit = true) { putString(KEY_SETTINGS, jsonString) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
        }
    }
}



