package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.BulbGroup
import com.rtapps.bulbous.model.WizBulb
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Storage-seam tests for [BulbStoragePersistenceAdapter]: the debounced-write cache must flush
 * synchronously on [BulbStoragePersistenceAdapter.close] (desktop exit / repository close), and
 * closing a never-initialized adapter must not overwrite a good store. Runs against a throwaway
 * `user.home` (see [withStorageHome]).
 */
class BulbStoragePersistenceAdapterTest {

    private val bulb = WizBulb(ip = "192.168.1.10", mac = "AABBCCDDEEFF", alias = "Cocina", isHidden = true)

    @Test
    fun `close flushes bulbs and settings still inside the debounce window`() = runTest {
        withStorageHome {
            val adapter = BulbStoragePersistenceAdapter(BulbStorage())
            val settings = AppSettings(
                activeHomeId = "home-2",
                groups = listOf(BulbGroup(id = "group_1", name = "Sala", bulbMacs = listOf(bulb.mac)))
            )

            // Cache-only writes: the 1s debounce has not elapsed.
            adapter.saveAllBulbs(listOf(bulb))
            adapter.saveSettings(settings)
            adapter.close()

            val loadedBulbs = FileBulbStorage().loadBulbs()
            assertEquals(bulb.mac, loadedBulbs.single().mac)
            assertEquals(true, loadedBulbs.single().isHidden)
            val loadedSettings = FileBulbStorage().loadSettings()
            assertEquals("home-2", loadedSettings.activeHomeId)
            assertEquals(listOf(bulb.mac), loadedSettings.groups.single().bulbMacs)
        }
    }

    @Test
    fun `flushed state loads back through a fresh adapter`() = runTest {
        withStorageHome {
            val first = BulbStoragePersistenceAdapter(BulbStorage())
            first.saveAllBulbs(listOf(bulb))
            first.close()

            // A fresh adapter over the same store = app restart on the storage seam.
            val second = BulbStoragePersistenceAdapter(BulbStorage())
            assertEquals(bulb.mac, second.loadAllBulbs().getOrThrow().single().mac)
            second.close()
        }
    }

    @Test
    fun `close without any write leaves the existing store untouched`() = runTest {
        withStorageHome {
            FileBulbStorage().saveBulbs(listOf(bulb.copy(alias = "Original")))
            val before = storageFile("bulbs.json").readText()

            BulbStoragePersistenceAdapter(BulbStorage()).close()

            assertEquals(before, storageFile("bulbs.json").readText())
        }
    }
}
