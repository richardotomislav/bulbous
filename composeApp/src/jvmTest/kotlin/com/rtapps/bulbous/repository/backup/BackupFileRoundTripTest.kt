package com.rtapps.bulbous.repository.backup

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import com.rtapps.bulbous.repository.core.FileBulbStorage
import com.rtapps.bulbous.repository.core.storageFile
import com.rtapps.bulbous.repository.core.withStorageHome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The backup round trip over real files: the desktop store writes bulbs.json/settings.json in a
 * throwaway `user.home` (see [withStorageHome]) and the export is handed over as an actual JSON
 * file on disk, exactly as the Ajustes file dialog would produce it.
 */
class BackupFileRoundTripTest {

    private val bulbs = listOf(
        WizBulb(
            ip = "192.168.1.10",
            mac = "AABBCCDDEEFF",
            alias = "Cocina",
            state = true,
            dimming = 42,
            temp = 3200,
            homeId = "home-2",
            isOnline = true,
            isHidden = true
        ),
        WizBulb(ip = "192.168.1.11", mac = "112233445566", alias = "Salon")
    )

    private val settings = AppSettings(
        darkTheme = true,
        isOnboarded = true,
        activeHomeId = "home-2",
        homes = listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa", ssid = "wifi-casa")),
        rooms = listOf(Room(id = "room_1", name = "Sala", bulbMacs = listOf("AABBCCDDEEFF"), homeId = "home-2")),
        scenes = listOf(
            CapturedScene(
                id = "scene_1",
                name = "Cine",
                scopeMacs = listOf("room_1"),
                params = SceneParams(state = true, dimming = 30, temp = 2700)
            )
        ),
        language = "es"
    )

    private fun desktopStore() = BulbStoragePersistenceAdapter(BulbStorage())

    @Test
    fun `export to a real file, wipe, import from it restores the identical state`() = runTest {
        withStorageHome {
            val seeded = desktopStore()
            seeded.saveAllBulbs(bulbs)
            seeded.saveSettings(settings)
            seeded.close() // flushes the adapter's debounce window into the real files

            val backupFile = storageFile("wiz-backup.json")
            backupFile.writeText(BackupService(desktopStore()).export().getOrThrow())

            val wiped = desktopStore()
            wiped.clearAllBulbs()
            wiped.saveSettings(AppSettings())
            wiped.close()
            assertEquals(emptyList(), FileBulbStorage().loadBulbs(), "the store starts empty")
            assertEquals(AppSettings(), FileBulbStorage().loadSettings())

            val restoring = desktopStore()
            val restored = BackupService(restoring).restore(backupFile.readText()).getOrThrow()
            restoring.close()

            assertEquals(bulbs, FileBulbStorage().loadBulbs(), "bulbs survive the file round trip")
            assertEquals(settings, FileBulbStorage().loadSettings())
            assertEquals(bulbs, restored.bulbs)
        }
    }

    @Test
    fun `a file the app cannot read is refused and the stored files stay untouched`() = runTest {
        withStorageHome {
            val seeded = desktopStore()
            seeded.saveAllBulbs(bulbs)
            seeded.saveSettings(settings)
            seeded.close()
            val storedBulbs = storageFile("bulbs.json").readText()
            val storedSettings = storageFile("settings.json").readText()

            // An older format version and a JSON fragment: neither may reach the store.
            val refused = listOf(
                """{"version":0,"bulbs":[{"ip":"10.0.0.5","mac":"DEADBEEF0001"}]}""",
                "{ not json at all"
            )

            for (payload in refused) {
                val file = storageFile("foreign.json")
                file.writeText(payload)
                val result = BackupService(desktopStore()).restore(file.readText())
                assertTrue(result.isFailure, "refused: $payload")
                assertEquals(storedBulbs, storageFile("bulbs.json").readText())
                assertEquals(storedSettings, storageFile("settings.json").readText())
            }
        }
    }
}
