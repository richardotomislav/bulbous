package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.Timer
import com.rtapps.bulbous.model.WizBulb
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Storage-seam tests for the desktop JSON store ([FileBulbStorage]): round trips, corrupt-file
 * quarantine, and atomic-write behavior. Runs against a throwaway `user.home` (see
 * [withStorageHome]) so no real configuration is touched.
 */
class FileBulbStorageTest {

    private fun bulb(
        mac: String = "AABBCCDDEEFF",
        ip: String = "192.168.1.10",
        alias: String = "",
        isHidden: Boolean = false
    ) = WizBulb(ip = ip, mac = mac, alias = alias, isHidden = isHidden)

    // ── round trips ──────────────────────────────────────────────────

    @Test
    fun `hidden flag round-trips through the storage file`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            storage.saveBulbs(listOf(bulb(alias = "Cocina", isHidden = true)))

            val loaded = storage.loadBulbs()

            assertEquals(1, loaded.size)
            assertEquals("Cocina", loaded.single().alias)
            assertEquals(true, loaded.single().isHidden)
        }
    }

    @Test
    fun `settings round-trip preserves Rooms and home assignment`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            val settings = AppSettings(
                activeHomeId = "home-2",
                language = "es",
                rooms = listOf(
                    Room(
                        id = "room_1",
                        name = "Sala",
                        bulbMacs = listOf("AABBCCDDEEFF", "112233445566"),
                        homeId = "home-2"
                    )
                )
            )

            storage.saveSettings(settings)

            assertEquals(settings, storage.loadSettings())
        }
    }

    @Test
    fun `settings file written before the language setting decodes as system`() = runTest {
        withStorageHome {
            // Exactly the shape written before ticket #16 added `language`, plus a tag a later
            // build could have dropped: both must decode (a failure would quarantine the whole
            // settings file) and fall back to the device locale.
            storageFile("settings.json").writeText("""{"darkTheme":true,"followSystem":false}""")
            assertEquals(AppSettings.LANGUAGE_SYSTEM, FileBulbStorage().loadSettings().language)

            storageFile("settings.json").writeText("""{"language":"de"}""")
            assertEquals("de", FileBulbStorage().loadSettings().languageTag)
        }
    }

    @Test
    fun `legacy bulbs file without the hidden flag still decodes`() = runTest {
        withStorageHome {
            // Exactly the shape written before ticket #4 added isHidden.
            storageFile("bulbs.json").writeText(
                """[{"ip":"192.168.1.10","mac":"AABBCCDDEEFF","alias":"Cocina","state":true,"dimming":42}]"""
            )

            val loaded = FileBulbStorage().loadBulbs()

            assertEquals(1, loaded.size)
            assertEquals("Cocina", loaded.single().alias)
            assertFalse(loaded.single().isHidden)
        }
    }

    @Test
    fun `captured Scenes round-trip through the settings file`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            val settings = AppSettings(
                scenes = listOf(
                    CapturedScene(
                        id = "scene_2",
                        name = "Noche",
                        scopeMacs = listOf("AABBCCDDEEFF", "112233445566"),
                        params = SceneParams(state = false, dimming = 100, r = 255, g = 0, b = 0, sceneId = 5)
                    ),
                    CapturedScene(
                        id = "scene_1",
                        name = "Salon relajado",
                        scopeMacs = listOf("room_1"),
                        params = SceneParams(state = true, dimming = 60, temp = 2700)
                    )
                )
            )

            storage.saveSettings(settings)

            // A fresh storage instance over the same file: the restart path, JSON included.
            assertEquals(settings.scenes, FileBulbStorage().loadSettings().scenes)
        }
    }

    @Test
    fun `legacy settings file without scenes still decodes`() = runTest {
        withStorageHome {
            // Settings payload from before ticket #10 added `scenes` (additive schema note there).
            storageFile("settings.json").writeText("""{"isOnboarded":true,"activeHomeId":"default"}""")

            assertTrue(FileBulbStorage().loadSettings().scenes.isEmpty())
        }
    }

    @Test
    fun `Schedules and Timers round-trip through the settings file`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            val now = 1_762_000_000_000L
            val settings = AppSettings(
                schedules = listOf(
                    Schedule(
                        id = "schedule_1",
                        target = "AABBCCDDEEFF",
                        hour = 23,
                        minute = 30,
                        days = setOf(1, 2, 3, 4, 5),
                        action = ActionRef.Power(on = false)
                    ),
                    Schedule(
                        id = "schedule_2",
                        enabled = false,
                        target = "room_1",
                        hour = 7,
                        minute = 5,
                        days = setOf(6, 7),
                        action = ActionRef.Scene(sceneId = "scene_1")
                    ),
                    Schedule(
                        id = "schedule_3",
                        target = "112233445566",
                        hour = 8,
                        minute = 0,
                        days = setOf(3),
                        action = ActionRef.Mode(LightMode.RELAX)
                    )
                ),
                timers = listOf(Timer("timer_1", fireAt = now, target = "room_1", action = ActionRef.Mode(LightMode.NIGHT))),
                lastSeenAt = now
            )

            storage.saveSettings(settings)

            // A fresh storage instance over the same file: the restart path, JSON included.
            val loaded = FileBulbStorage().loadSettings()
            assertEquals(settings.schedules, loaded.schedules)
            assertEquals(settings.timers, loaded.timers)
            assertEquals(now, loaded.lastSeenAt)
        }
    }

    @Test
    fun `legacy settings file without schedules still decodes`() = runTest {
        withStorageHome {
            // Settings payload from before ticket #24 added `schedules`/`timers`/`lastSeenAt`.
            storageFile("settings.json").writeText("""{"isOnboarded":true,"activeHomeId":"default"}""")

            val loaded = FileBulbStorage().loadSettings()

            assertTrue(loaded.schedules.isEmpty())
            assertTrue(loaded.timers.isEmpty())
            assertEquals(0L, loaded.lastSeenAt)
            assertTrue(loaded.isOnboarded)
        }
    }

    @Test
    fun `an action naming a mode this build dropped decodes as unknown, not as a broken file`() = runTest {
        withStorageHome {
            // What a future build's settings file looks like to this one: the mode is gone, the
            // rest of the settings must survive it (same reasoning as the `language` field).
            storageFile("settings.json").writeText(
                """
                {
                  "isOnboarded": true,
                  "schedules": [
                    {
                      "id": "schedule_1",
                      "target": "AABBCCDDEEFF",
                      "hour": 23,
                      "minute": 30,
                      "days": [5],
                      "action": { "type": "mode", "modeId": "CANDLELIGHT" }
                    }
                  ]
                }
                """.trimIndent()
            )

            val loaded = FileBulbStorage().loadSettings()

            assertTrue(loaded.isOnboarded)
            val action = loaded.schedules.single().action
            assertEquals(ActionRef.Mode("CANDLELIGHT"), action)
            assertNull((action as ActionRef.Mode).mode)
        }
    }

    @Test
    fun `null bulb fields decode to their defaults instead of quarantining the store`() = runTest {
        withStorageHome {
            // Written by a foreign or hand-edited producer: valid JSON, but null where the schema
            // wants a value. Only ip/mac may drop their entry (see the test below); everything
            // else must coerce to its default and leave the store readable.
            storageFile("bulbs.json").writeText(
                """[{"ip":"192.168.1.10","mac":"AABBCCDDEEFF","alias":null,"dimming":null,"homeId":null,"isHidden":null,"iconType":null}]"""
            )

            val loaded = FileBulbStorage().loadBulbs()

            assertEquals(1, loaded.size)
            assertEquals("", loaded.single().alias)
            assertEquals(100, loaded.single().dimming)
            assertEquals("default", loaded.single().homeId)
            assertFalse(loaded.single().isHidden)
            assertFalse(storageFile("bulbs.json.bak").exists(), "a null field must not quarantine the store")
        }
    }

    @Test
    fun `an entry with a null identity is dropped without quarantining the rest of the store`() = runTest {
        withStorageHome {
            // ip/mac have no default to coerce to, so that entry cannot become a bulb — but it
            // must not take its neighbours down with it either.
            storageFile("bulbs.json").writeText(
                """[{"ip":null,"mac":"AABBCCDDEEFF"},{"ip":"192.168.1.11","mac":"112233445566","alias":"Cocina"}]"""
            )

            val loaded = FileBulbStorage().loadBulbs()

            assertEquals(1, loaded.size)
            assertEquals("112233445566", loaded.single().mac)
            assertEquals("Cocina", loaded.single().alias)
            assertFalse(storageFile("bulbs.json.bak").exists(), "the readable entry must not be quarantined away")
        }
    }

    @Test
    fun `null settings fields decode to their defaults instead of resetting the file`() = runTest {
        withStorageHome {
            storageFile("settings.json").writeText(
                """{"language":null,"isOnboarded":null,"activeHomeId":null,"followSystem":null}"""
            )

            val loaded = FileBulbStorage().loadSettings()

            assertEquals(AppSettings(), loaded)
            assertFalse(storageFile("settings.json.bak").exists(), "a null field must not reset the settings")
        }
    }

    // ── corrupt file quarantine ──────────────────────────────────────

    @Test
    fun `corrupt bulbs file is quarantined instead of wiped`() = runTest {
        withStorageHome {
            val corrupt = """{"bulbs": [ this is not json"""
            storageFile("bulbs.json").writeText(corrupt)

            val storage = FileBulbStorage()
            assertTrue(storage.loadBulbs().isEmpty())

            val quarantine = storageFile("bulbs.json.bak")
            assertTrue(quarantine.exists(), "corrupt file must be renamed aside, not left to be overwritten")
            assertEquals(corrupt, quarantine.readText())

            // A later save writes a fresh file; the quarantined bytes stay recoverable.
            storage.saveBulbs(listOf(bulb()))
            assertEquals(1, storage.loadBulbs().size)
            assertEquals(1, storageDir().listFiles()!!.count { it.name == "bulbs.json" })
            assertEquals(corrupt, quarantine.readText())
        }
    }

    @Test
    fun `corrupt settings file is quarantined instead of reset silently`() = runTest {
        withStorageHome {
            val corrupt = """{"darkTheme": tru"""
            storageFile("settings.json").writeText(corrupt)

            val loaded = FileBulbStorage().loadSettings()

            assertEquals(AppSettings(), loaded)
            assertTrue(storageFile("settings.json.bak").exists())
            assertEquals(corrupt, storageFile("settings.json.bak").readText())
        }
    }

    // ── atomic writes ────────────────────────────────────────────────

    @Test
    fun `save leaves no temp file behind`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            storage.saveBulbs(listOf(bulb(alias = "Cocina")))

            assertEquals(listOf("bulbs.json"), storageDir().listFiles()!!.map { it.name })
            assertEquals("Cocina", storage.loadBulbs().single().alias)
        }
    }

    @Test
    fun `failed save leaves the previously persisted bulbs intact`() = runTest {
        withStorageHome {
            val storage = FileBulbStorage()
            storage.saveBulbs(listOf(bulb(alias = "Original")))

            // Block the temp path the atomic write needs: the save cannot complete, and the last
            // good file must survive it (write-in-place would have clobbered it).
            assertTrue(storageFile("bulbs.json.tmp").mkdir())

            storage.saveBulbs(listOf(bulb(mac = "112233445566", ip = "192.168.1.99", alias = "Nueva")))

            assertEquals("Original", storage.loadBulbs().single().alias)
        }
    }
}
