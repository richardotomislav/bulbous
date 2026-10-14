package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import kotlinx.serialization.json.Json

/**
 * Expand-step read path for settings persisted by the groups era, i.e. before Rooms replaced
 * groups (ticket #8). Two things are upgraded on load: the groups-era settings key (read through
 * [AppSettings.rooms]'s `@JsonNames`, never written) and groups-era Room ids. Every write uses
 * the Rooms schema, so this file is the only place legacy vocabulary is allowed to survive.
 */
private const val LEGACY_ROOM_ID_PREFIX = "group_"

private val persistedJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * Reads persisted settings JSON. Throws on malformed input so callers keep their own corrupt-file
 * fallback instead of silently losing the user's setup.
 */
fun decodeStoredSettings(jsonString: String): AppSettings =
    persistedJson.decodeFromString<AppSettings>(jsonString).withLegacyRoomsUpgraded()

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
