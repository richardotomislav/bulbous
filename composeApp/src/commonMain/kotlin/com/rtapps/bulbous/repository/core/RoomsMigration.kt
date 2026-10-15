package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Expand-step read path for settings persisted by the groups era, i.e. before Rooms replaced
 * groups (ticket #8). Two things are upgraded on load: the groups-era settings key and groups-era
 * Room ids. Every write uses the Rooms schema, so this file is the only place legacy vocabulary
 * is allowed to survive.
 */
private const val LEGACY_ROOMS_KEY = "groups"
private const val LEGACY_ROOM_ID_PREFIX = "group_"

/**
 * Same read tolerance as the bulbs store ([decodeStoredBulbs]): unknown keys are tolerated for
 * additive schema changes, and `coerceInputValues` maps a JSON `null` on a defaulted field to that
 * default instead of quarantining the whole settings file. Malformed JSON still throws.
 */
private val persistedJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/**
 * Reads persisted settings JSON. Throws on malformed input so callers keep their own corrupt-file
 * fallback instead of silently losing the user's setup.
 */
fun decodeStoredSettings(jsonString: String): AppSettings =
    persistedJson.decodeFromString<AppSettings>(jsonString.toRoomsSchema()).withLegacyRoomsUpgraded()

/** Renames the groups-era settings key so the current schema decodes the rest of the file as-is. */
private fun String.toRoomsSchema(): String {
    val root = persistedJson.parseToJsonElement(this) as? JsonObject ?: return this
    if ("rooms" in root) return this
    val legacyRooms = root[LEGACY_ROOMS_KEY] ?: return this
    val roomsSchema = root.toMutableMap().apply { remove(LEGACY_ROOMS_KEY) }
    return JsonObject(roomsSchema + ("rooms" to legacyRooms)).toString()
}

/** Rewrites groups-era Room ids ("group_[timestamp]") to Rooms-era ids ("room_[timestamp]"). */
private fun AppSettings.withLegacyRoomsUpgraded(): AppSettings =
    if (rooms.none { it.id.startsWith(LEGACY_ROOM_ID_PREFIX) }) {
        this
    } else {
        copy(
            rooms = rooms.map { room ->
                if (room.id.startsWith(LEGACY_ROOM_ID_PREFIX)) {
                    room.copy(id = WizBulb.ROOM_MAC_PREFIX + room.id.removePrefix(LEGACY_ROOM_ID_PREFIX))
                } else {
                    room
                }
            }
        )
    }
