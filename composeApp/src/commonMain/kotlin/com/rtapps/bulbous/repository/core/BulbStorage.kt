package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.util.AppLogger
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray

/**
 * Platform-agnostic storage for known WiZ bulbs.
 * Persists bulb configurations (IP, MAC, alias) across app restarts.
 */
expect class BulbStorage {
    constructor()
    
    /**
     * Load all previously known bulbs from storage.
     */
    suspend fun loadBulbs(): List<WizBulb>
    
    /**
     * Save the current list of bulbs to storage.
     */
    suspend fun saveBulbs(bulbs: List<WizBulb>)
    
    /**
     * Clear all stored bulbs.
     */
    suspend fun clearBulbs()

    /**
     * Load app settings from storage.
     */
    suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings

    /**
     * Save app settings to storage.
     */
    suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings)
}

/**
 * The storage decoder. Beyond plain leniency, `coerceInputValues` is what the store's null
 * tolerance rests on: a JSON `null` on a field that has a default (every field except `ip`/`mac`)
 * decodes to that default instead of throwing, where a single such field used to make the whole
 * file unreadable and get it quarantined (ticket #4 / spec story 43).
 */
private val storedBulbsJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

private val logger = AppLogger("BulbStorage")

/**
 * Decodes the persisted bulb list entry by entry, so one entry the schema cannot represent — a
 * null or missing `ip`/`mac`, which have no default to coerce to — is dropped (and logged) instead
 * of taking every other bulb in the store down with it. Throws only when [text] is not a JSON
 * array, i.e. when the file as a whole is unreadable; the storages still quarantine that.
 */
fun decodeStoredBulbs(text: String): List<StoredBulbData> =
    storedBulbsJson.parseToJsonElement(text).jsonArray.mapIndexedNotNull { index, entry ->
        try {
            storedBulbsJson.decodeFromJsonElement(StoredBulbData.serializer(), entry)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.e(
                "BulbStorage",
                "Dropping an unreadable stored bulb entry",
                context = mapOf("index" to index),
                throwable = e
            )
            null
        }
    }

/**
 * Simple data class for persisting bulb info.
 * Stores all essential bulb state so it can be restored across app restarts.
 */
@Serializable
data class StoredBulbData(
    val ip: String,
    val mac: String,
    val alias: String = "",
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val cctRange: List<Int>? = null,
    val moduleName: String? = null,
    val isOnline: Boolean = false,
    val homeId: String = "default",
    val iconType: BulbIconType = BulbIconType.STANDARD,
    /**
     * Schema note (ticket #4, 2026-10-14): added `isHidden`. Additive only — the default keeps
     * pre-existing bulbs.json / SharedPreferences payloads (which have no such key) decodable,
     * and no existing key was renamed or repurposed.
     */
    val isHidden: Boolean = false
)

/**
 * [this] as the storage layer keeps it. The single bulb<->storage mapping: both platform stores
 * and the backup/restore path (repository/backup) go through it, so a field added to [WizBulb]
 * cannot end up persisted by one of them and silently dropped by another.
 */
fun WizBulb.toStoredBulbData(): StoredBulbData = StoredBulbData(
    ip = ip,
    mac = mac,
    alias = alias,
    state = state,
    dimming = dimming,
    sceneId = sceneId,
    temp = temp,
    r = r,
    g = g,
    b = b,
    cctRange = cctRange,
    moduleName = moduleName,
    isOnline = isOnline,
    homeId = homeId,
    iconType = iconType,
    isHidden = isHidden
)

/** The bulb a stored entry describes. Signal strength, speed and capabilities are runtime state and are not stored. */
fun StoredBulbData.toWizBulb(): WizBulb = WizBulb(
    ip = ip,
    mac = mac,
    alias = alias,
    state = state,
    dimming = dimming,
    sceneId = sceneId,
    temp = temp,
    r = r,
    g = g,
    b = b,
    cctRange = cctRange,
    moduleName = moduleName,
    isOnline = isOnline,
    homeId = homeId,
    iconType = iconType,
    isHidden = isHidden
)



