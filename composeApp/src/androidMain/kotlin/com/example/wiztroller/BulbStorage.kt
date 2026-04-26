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
            storedBulbs.map { 
                WizBulb(
                    ip = it.ip,
                    mac = it.mac,
                    alias = it.alias,
                    state = false,
                    dimming = 100,
                    sceneId = 0,
                    rssi = 0
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    actual suspend fun saveBulbs(bulbs: List<WizBulb>) {
        val prefs = prefs ?: return
        val storedBulbs = bulbs.map { 
            StoredBulbData(
                ip = it.ip,
                mac = it.mac,
                alias = it.alias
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
