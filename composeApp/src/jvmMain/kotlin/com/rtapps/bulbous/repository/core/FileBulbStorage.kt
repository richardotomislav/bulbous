package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * File-based implementation of BulbStorage for desktop using JSON.
 * Stores bulbs in a JSON file in the user's home directory.
 * More reliable than java.util.prefs.Preferences on Windows.
 *
 * Writes go through a temp file + rename ([writeAtomically]) and a file that fails to parse is
 * quarantined as `<name>.bak` instead of being left in place for the next save to overwrite.
 *
 * JVM-only by source-set location (`jvmMain`), not by the `expect`/`actual` mechanism —
 * this is a plain class with no `commonMain` `expect` counterpart, so it intentionally
 * does not use the `.jvm.kt` filename suffix reserved for `actual` implementations.
 */
class FileBulbStorage {

    private val logger = AppLogger("FileBulbStorage")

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
        if (!storageFile.exists()) return@withContext emptyList()
        try {
            val storedBulbs = json.decodeFromString<List<StoredBulbData>>(storageFile.readText())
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
            quarantine(storageFile)
            logger.e(
                "FileBulbStorage",
                "Failed to read bulbs file; quarantined instead of silently starting empty",
                context = mapOf("file" to storageFile.absolutePath),
                throwable = e
            )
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
                    iconType = bulb.iconType,
                    isHidden = bulb.isHidden
                )
            }
            writeAtomically(storageFile, json.encodeToString(storedBulbs))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "FileBulbStorage",
                "Failed to save bulbs; previously stored file kept",
                context = mapOf("file" to storageFile.absolutePath, "bulbCount" to bulbs.size),
                throwable = e
            )
        }
    }

    suspend fun clearBulbs() = withContext(Dispatchers.IO) {
        try {
            if (storageFile.exists()) {
                storageFile.delete()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "FileBulbStorage",
                "Failed to delete bulbs file",
                context = mapOf("file" to storageFile.absolutePath),
                throwable = e
            )
        }
    }

    suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings = withContext(Dispatchers.IO) {
        if (!settingsFile.exists()) return@withContext com.rtapps.bulbous.model.AppSettings()
        try {
            decodeStoredSettings(settingsFile.readText())
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            quarantine(settingsFile)
            logger.e(
                "FileBulbStorage",
                "Failed to read settings file; quarantined instead of silently resetting",
                context = mapOf("file" to settingsFile.absolutePath),
                throwable = e
            )
            com.rtapps.bulbous.model.AppSettings()
        }
    }

    suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings) = withContext(Dispatchers.IO) {
        try {
            writeAtomically(settingsFile, json.encodeToString(settings))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "FileBulbStorage",
                "Failed to save settings; previously stored file kept",
                context = mapOf("file" to settingsFile.absolutePath),
                throwable = e
            )
        }
    }

    /**
     * Renames a file that failed to parse aside as `<name>.bak`, so a later save cannot
     * overwrite the only copy of the user's data.
     */
    private fun quarantine(file: File) {
        val backup = File(file.parentFile, file.name + ".bak")
        if (backup.exists() && !backup.delete()) {
            logger.e(
                "FileBulbStorage",
                "Could not replace previous quarantine file",
                context = mapOf("file" to backup.absolutePath)
            )
        }
        if (!file.renameTo(backup)) {
            logger.e(
                "FileBulbStorage",
                "Could not quarantine corrupt file; the next save may overwrite it",
                context = mapOf("file" to file.absolutePath)
            )
        }
    }

    /**
     * Writes [content] to a temp file and renames it over [file], so a crash or power loss
     * mid-write can never leave a half-written store behind.
     */
    private fun writeAtomically(file: File, content: String) {
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            temp.writeText(content)
            try {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.isFile) {
                temp.delete()
            }
        }
    }
}
