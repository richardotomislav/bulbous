package com.rtapps.bulbous.repository.backup

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.repository.FakeBulbPersistence
import com.rtapps.bulbous.repository.core.StoredBulbData
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Backup/restore at the storage seam ([com.rtapps.bulbous.repository.core.BulbPersistence]) the
 * repository persists through: export -> wipe -> import -> identical state, plus the rejections that
 * must leave the stored state exactly as it was. Payloads the tests feed in are literal JSON on
 * purpose — that is the format users hand back, so a renamed key has to fail here.
 *
 * The JVM-side real-file variant lives in `jvmTest/.../repository/backup/BackupFileRoundTripTest.kt`.
 */
class BackupServiceTest {

    private val bulbs = listOf(
        WizBulb(
            ip = "192.168.1.10",
            mac = "AABBCCDDEEFF",
            alias = "Cocina",
            state = true,
            dimming = 42,
            sceneId = 7,
            temp = 3200,
            homeId = "home-2",
            isOnline = true,
            isHidden = true
        ),
        WizBulb(ip = "192.168.1.11", mac = "112233445566", alias = "Salon")
    )

    private val settings = AppSettings(
        darkTheme = true,
        followSystem = false,
        isOnboarded = true,
        activeHomeId = "home-2",
        autoSwitchHome = true,
        homes = listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa", ssid = "wifi-casa")),
        rooms = listOf(Room(id = "room_1", name = "Sala", bulbMacs = listOf("AABBCCDDEEFF"), homeId = "home-2")),
        scenes = listOf(
            CapturedScene(
                id = "scene_1",
                name = "Cine",
                scopeMacs = listOf("room_1"),
                params = SceneParams(state = true, dimming = 30, r = 10, g = 20, b = 30)
            )
        ),
        language = "es"
    )

    private fun seeded(): FakeBulbPersistence = FakeBulbPersistence().apply {
        seedBulbs(bulbs)
        seedSettings(settings)
    }

    private suspend fun FakeBulbPersistence.state() = loadAllBulbs().getOrThrow() to loadSettings().getOrThrow()

    /** Wipes the store the way a fresh install starts: no bulbs, default settings. */
    private suspend fun FakeBulbPersistence.wipe() {
        saveAllBulbs(emptyList())
        saveSettings(AppSettings())
    }

    // ── round trip ───────────────────────────────────────────────────

    @Test
    fun `export wipe import restores an identical state`() = runTest {
        val persistence = seeded()
        val exported = BackupService(persistence).export().getOrThrow()
        val before = persistence.state()

        persistence.wipe()
        assertEquals(emptyList(), persistence.loadAllBulbs().getOrThrow())
        assertEquals(AppSettings(), persistence.loadSettings().getOrThrow())

        val restored = BackupService(persistence).restore(exported).getOrThrow()

        assertEquals(bulbs, persistence.loadAllBulbs().getOrThrow())
        assertEquals(settings, persistence.loadSettings().getOrThrow())
        assertEquals(before, persistence.state())
        // The restore also reports the merged state, which is what the repository keeps in memory.
        assertEquals(bulbs, restored.bulbs)
        assertEquals(settings, restored.settings)
    }

    @Test
    fun `exported document carries the format version and every entity`() = runTest {
        val exported = BackupService(seeded()).export().getOrThrow()

        assertTrue(exported.contains("\"version\": $BACKUP_FORMAT_VERSION"), "the version is written: $exported")
        assertTrue(exported.contains("AABBCCDDEEFF"))
        assertTrue(exported.contains("room_1"))
        assertTrue(exported.contains("scene_1"))
        assertTrue(exported.contains("home-2"))
    }

    @Test
    fun `a backup of an empty app round-trips to an empty app`() = runTest {
        val persistence = FakeBulbPersistence()

        val restored = BackupService(persistence).restore(BackupService(persistence).export().getOrThrow())

        assertTrue(restored.isSuccess, "an empty document is still a valid one: ${restored.exceptionOrNull()?.message}")
    }

    // ── rejections: nothing may be written ───────────────────────────

    @Test
    fun `a legacy or unknown format version is rejected and leaves the state untouched`() = runTest {
        val persistence = seeded()
        val before = persistence.state()

        // Version 0 is the shape an older build could have written (groups-era settings key); the
        // version gate has to refuse anything this build does not read.
        for (version in listOf(0, 2)) {
            val payload = """
                {"version":$version,
                 "bulbs":[{"ip":"10.0.0.5","mac":"DEADBEEF0001"}],
                 "settings":{"groups":[{"id":"group_1","name":"Salon","bulbMacs":["DEADBEEF0001"]}]}}
            """.trimIndent()

            val result = BackupService(persistence).restore(payload)

            val error = assertIs<WizError.StorageError>(result.exceptionOrNull())
            assertTrue(
                error.message!!.contains("version $version"),
                "the reason names the version it refused: ${error.message}"
            )
            assertEquals(before, persistence.state())
        }
    }

    @Test
    fun `malformed json is rejected and leaves the state untouched`() = runTest {
        val persistence = seeded()
        val before = persistence.state()

        val result = BackupService(persistence).restore("{ this is not json")

        assertIs<WizError.StorageError>(result.exceptionOrNull())
        assertEquals(before, persistence.state())
    }

    @Test
    fun `a document that is only readable leniently is rejected and leaves the state untouched`() = runTest {
        val persistence = seeded()
        val before = persistence.state()

        // Unquoted keys are what a lenient parser accepts; an import must validate (#17), so a
        // foreign or hand-mangled file close to JSON is refused like any other unreadable one.
        val result = BackupService(persistence).restore("{version:1,bulbs:[]}")

        assertIs<WizError.StorageError>(result.exceptionOrNull())
        assertEquals(before, persistence.state())
    }

    @Test
    fun `a file whose bulb names an unknown home is rejected and leaves the state untouched`() = runTest {
        val persistence = seeded()
        val before = persistence.state()
        val payload = """{"version":1,"bulbs":[{"ip":"10.0.0.9","mac":"FFEE00112233","homeId":"nowhere"}]}"""

        val result = BackupService(persistence).restore(payload)

        val error = assertIs<WizError.StorageError>(result.exceptionOrNull())
        assertTrue(error.message!!.contains("unknown home"), "the reason names the dangling reference: ${error.message}")
        assertEquals(before, persistence.state())
    }

    @Test
    fun `a file with external IP or hostname on a bulb is rejected and leaves the state untouched`() = runTest {
        val persistence = seeded()
        val before = persistence.state()
        for (badIp in listOf("8.8.8.8", "172.32.0.1", "evil.example.com", "0.0.0.0", "255.255.255.255", "")) {
            val payload = """{"version":1,"bulbs":[{"ip":"$badIp","mac":"FFEE00112233"}]}"""
            val result = BackupService(persistence).restore(payload)
            val error = assertIs<WizError.StorageError>(result.exceptionOrNull())
            assertTrue(error.message!!.contains("disallowed IP"), "expected disallowed IP for '$badIp': ${error.message}")
            assertEquals(before, persistence.state())
        }
    }

    @Test
    fun `private, link-local, and loopback IPv4 bulb addresses are accepted on restore`() = runTest {
        for (goodIp in listOf("10.0.0.5", "172.16.0.1", "172.31.255.254", "192.168.1.50", "169.254.1.2", "127.0.0.1")) {
            val persistence = FakeBulbPersistence()
            val payload = """{"version":1,"bulbs":[{"ip":"$goodIp","mac":"FFEE00112233"}]}"""
            val restored = BackupService(persistence).restore(payload)
            assertTrue(restored.isSuccess, "expected '$goodIp' to be allowed: ${restored.exceptionOrNull()?.message}")
        }
    }

    @Test
    fun `a file naming the same mac twice keeps the last entry instead of duplicating it`() = runTest {
        val persistence = FakeBulbPersistence()
        val payload = """
            {"version":1,"bulbs":[{"ip":"10.0.0.9","mac":"FFEE00112233"},{"ip":"10.0.0.10","mac":"FFEE00112233"}]}
        """.trimIndent()

        val restored = BackupService(persistence).restore(payload).getOrThrow()

        assertEquals(listOf("FFEE00112233"), restored.bulbs.map { it.mac })
        assertEquals("10.0.0.10", persistence.loadAllBulbs().getOrThrow().single().ip)
    }

    // ── merging ──────────────────────────────────────────────────────

    @Test
    fun `restore merges instead of replacing and the file wins on a clash`() = runTest {
        val persistence = FakeBulbPersistence().apply {
            // Locally known: one bulb the file does not carry, at a MAC the file also has.
            seedBulbs(listOf(WizBulb(ip = "192.168.1.99", mac = "LOCAL0000001", alias = "Local")))
            seedSettings(AppSettings(homes = listOf(WizHome.DEFAULT), language = "en"))
        }
        val payload = """
            {"version":1,
             "bulbs":[{"ip":"10.0.0.5","mac":"DEADBEEF0002","alias":"Del archivo"},
                      {"ip":"192.168.1.99","mac":"LOCAL0000001","alias":"Renombrada"}],
             "settings":{"homes":[{"id":"default","name":"My Home"},{"id":"home-2","name":"Casa"}],
                         "rooms":[{"id":"room_1","name":"Sala","bulbMacs":["AABBCCDDEEFF"],"homeId":"home-2"}],
                         "scenes":[{"id":"scene_1","name":"Cine","scopeMacs":["room_1"],
                                    "params":{"state":true,"dimming":30}}],
                         "activeHomeId":"home-2",
                         "language":"es"}}
        """.trimIndent()

        val restored = BackupService(persistence).restore(payload).getOrThrow()

        val merged = persistence.loadAllBulbs().getOrThrow().associateBy { it.mac }
        assertEquals(setOf("LOCAL0000001", "DEADBEEF0002"), merged.keys, "both sides survive")
        assertEquals("Renombrada", merged.getValue("LOCAL0000001").alias, "the file wins on a MAC clash")
        assertEquals(listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa")), restored.settings.homes)
        assertEquals(listOf(Room(id = "room_1", name = "Sala", bulbMacs = listOf("AABBCCDDEEFF"), homeId = "home-2")), restored.settings.rooms)
        assertEquals(listOf("scene_1"), restored.settings.scenes.map { it.id })
        assertEquals("es", restored.settings.language, "settings in the file are applied")
    }

    @Test
    fun `an active home the merged set does not resolve falls back to the local one`() = runTest {
        val persistence = FakeBulbPersistence().apply {
            seedSettings(
                AppSettings(homes = listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa")), activeHomeId = "home-2")
            )
        }
        val payload = """{"version":1,"settings":{"homes":[{"id":"default","name":"My Home"}],"activeHomeId":"ghost"}}"""

        val restored = BackupService(persistence).restore(payload).getOrThrow()

        assertEquals("home-2", restored.settings.activeHomeId)
    }

    @Test
    fun `merge keeps every entity that only one side has`() {
        val current = BackupFile(
            bulbs = listOf(StoredBulbData(ip = "a", mac = "M1")),
            settings = AppSettings(
                homes = listOf(WizHome.DEFAULT),
                rooms = listOf(Room(id = "room_1", name = "Sala")),
                scenes = listOf(CapturedScene("scene_1", "Cine", listOf("room_1"), SceneParams(true, 30)))
            )
        )
        val incoming = BackupFile(
            bulbs = listOf(StoredBulbData(ip = "b", mac = "M2")),
            settings = AppSettings(homes = listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa")))
        )

        val merged = incoming.mergedWith(current)

        assertEquals(listOf("M1", "M2"), merged.bulbs.map { it.mac })
        assertEquals(listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa")), merged.settings.homes)
        assertEquals(listOf("room_1"), merged.settings.rooms.map { it.id })
        assertEquals(listOf("scene_1"), merged.settings.scenes.map { it.id })
        assertEquals(BACKUP_FORMAT_VERSION, merged.version)
    }

    @Test
    fun `validation rejects blank ids but accepts a document the app wrote`() {
        val blankBulb = BackupFile(bulbs = listOf(StoredBulbData(ip = "a", mac = " ")))
        assertNotNull(blankBulb.validationError())

        val blankHome = BackupFile(settings = AppSettings(homes = listOf(WizHome(id = "", name = "Nowhere"))))
        assertNotNull(blankHome.validationError())

        val orphanBulb = BackupFile(bulbs = listOf(StoredBulbData(ip = "a", mac = "M1", homeId = "ghost")))
        assertNotNull(orphanBulb.validationError())

        assertTrue(BackupFile().validationError() == null)
    }
}
