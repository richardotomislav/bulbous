package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import java.io.File

/**
 * File-based implementation of BulbStorage for desktop using JSON.
 * Stores bulbs in a JSON file in the user's home directory.
 * More reliable than java.util.prefs.Preferences on Windows.
 *
 * JVM-only by source-set location (`jvmMain`), not by the `expect`/`actual` mechanism —
 * this is a plain class with no `commonMain` `expect` counterpart, so it intentionally
 * does not use the `.jvm.kt` filename suffix reserved for `actual` implementations.
 */
class FileBulbStorage {

    companion object {
        private const val STORAGE_DIR = ".wiz_controller"
        private const val STORAGE_FILE = "bulbs.json"
        private const val SETTINGS_FILE = "settings.json"
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = true
        }
    }

    private val storageFile: File by lazy {
        val dir = File(System.getProperty("user.home"), STORAGE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        File(dir, STORAGE_FILE)
    }

    private val settingsFile: File by lazy {
        val dir = File(System.getProperty("user.home"), STORAGE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        File(dir, SETTINGS_FILE)
    }

    suspend fun loadBulbs(): List<WizBulb> = withContext(Dispatchers.IO) {
        try {
            if (storageFile.exists()) {
                val jsonString = storageFile.readText()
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
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            emptyList()
        }
    }

    suspend fun saveBulbs(bulbs: List<WizBulb>) = withContext(Dispatchers.IO) {
        try {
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
            val jsonString = json.encodeToString(storedBulbs)
            storageFile.writeText(jsonString)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Ignore write errors
        }
    }

    suspend fun clearBulbs() = withContext(Dispatchers.IO) {
        try {
            if (storageFile.exists()) {
                storageFile.delete()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Ignore delete errors
        }
    }

    suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings = withContext(Dispatchers.IO) {
        try {
            if (settingsFile.exists()) {
                val jsonString = settingsFile.readText()
                json.decodeFromString(jsonString)
            } else {
                com.rtapps.bulbous.model.AppSettings()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            com.rtapps.bulbous.model.AppSettings()
        }
    }

    suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings) = withContext(Dispatchers.IO) {
        try {
            val jsonString = json.encodeToString(settings)
            settingsFile.writeText(jsonString)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Ignore write errors
        }
    }
}



