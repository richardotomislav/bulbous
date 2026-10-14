package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.Room
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Migration of data persisted by the groups era (virtual-bulb membership, `group_`-prefixed ids,
 * the `"groups"` settings key) into the Rooms schema. Fixtures are raw JSON, exactly as an older
 * build wrote them — the same read path [decodeStoredSettings] the platform storages call.
 */
class RoomsMigrationTest {

    /** Settings file written by a groups-era build (settings.json / `app_settings_json`). */
    private val groupsEraSettings = """
        {
            "activeHomeId": "home-2",
            "isOnboarded": true,
            "groups": [
                {
                    "id": "group_1699999999999",
                    "name": "Cocina",
                    "bulbMacs": ["a8bb50a4f94d", "a8bb50a4f94e"],
                    "homeId": "home-2",
                    "iconType": "DESK"
                }
            ]
        }
    """.trimIndent()

    @Test
    fun `groups-era settings load as Rooms with upgraded ids`() {
        val settings = decodeStoredSettings(groupsEraSettings)

        assertEquals(
            listOf(
                Room(
                    id = "room_1699999999999",
                    name = "Cocina",
                    bulbMacs = listOf("a8bb50a4f94d", "a8bb50a4f94e"),
                    homeId = "home-2",
                    iconType = BulbIconType.DESK
                )
            ),
            settings.rooms
        )
    }

    @Test
    fun `groups-era settings keep every other persisted field`() {
        val settings = decodeStoredSettings(groupsEraSettings)

        assertEquals("home-2", settings.activeHomeId)
        assertTrue(settings.isOnboarded)
    }

    @Test
    fun `rooms-era settings load unchanged`() {
        val settings = decodeStoredSettings(
            """
            {
                "rooms": [
                    {
                        "id": "room_1700000000000",
                        "name": "Comedor",
                        "bulbMacs": [],
                        "homeId": "default",
                        "iconType": "CEILING"
                    }
                ]
            }
            """.trimIndent()
        )

        assertEquals("room_1700000000000", settings.rooms.single().id)
        assertEquals("Comedor", settings.rooms.single().name)
    }

    @Test
    fun `malformed settings JSON is surfaced to the caller, not silently defaulted`() {
        assertFailsWith<Exception> { decodeStoredSettings("{ not json") }
    }

    @Test
    fun `writing settings uses the rooms key and survives a round trip`() {
        val settings = AppSettings(rooms = listOf(Room(id = "room_1700000000000", name = "Cocina")))

        val encoded = Json.encodeToString(settings)

        assertTrue(encoded.contains("\"rooms\""), "Rooms must be written under the Rooms key: $encoded")
        assertFalse(encoded.contains("\"groups\""), "The groups-era key must never be written: $encoded")
        assertEquals(settings, decodeStoredSettings(encoded))
    }
}
