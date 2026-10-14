package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.Room
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * End-to-end migration check on the desktop storage seam: a real groups-era `settings.json` must
 * load as Rooms, and the next save must write the Rooms schema with no groups-era key or ids.
 */
class RoomsStorageMigrationTest {

    @Test
    fun `a groups-era settings file loads as Rooms and is rewritten in the Rooms schema`() = runTest {
        withStorageHome {
            storageFile("settings.json").writeText(
                """
                {
                    "activeHomeId": "home-2",
                    "groups": [
                        {
                            "id": "group_1699999999999",
                            "name": "Cocina",
                            "bulbMacs": ["a8bb50a4f94d"],
                            "homeId": "home-2",
                            "iconType": "DESK"
                        }
                    ]
                }
                """.trimIndent()
            )

            val storage = FileBulbStorage()
            val loaded = storage.loadSettings()

            assertEquals(
                listOf(
                    Room(
                        id = "room_1699999999999",
                        name = "Cocina",
                        bulbMacs = listOf("a8bb50a4f94d"),
                        homeId = "home-2",
                        iconType = BulbIconType.DESK
                    )
                ),
                loaded.rooms
            )
            assertEquals("home-2", loaded.activeHomeId)

            storage.saveSettings(loaded)

            val rewritten = storageFile("settings.json").readText()
            assertTrue(rewritten.contains("\"rooms\""), "Rooms must be written under the Rooms key: $rewritten")
            assertFalse(rewritten.contains("group"), "No groups-era vocabulary may be written back: $rewritten")
        }
    }
}
