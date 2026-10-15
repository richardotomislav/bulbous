package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import com.rtapps.bulbous.repository.core.FileBulbStorage
import com.rtapps.bulbous.repository.core.withStorageHome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * End-to-end data-safety test for the desktop exit path: [BulbRepository.close] must flush the
 * pending debounced window through the real [BulbStoragePersistenceAdapter] into the JSON file,
 * with no virtual-time advance in between (the tray Exit path exits immediately).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RepositoryCloseFlushTest {

    @Test
    fun `close persists the last change to the desktop file store`() = runTest {
        withStorageHome {
            val protocol = FakeBulbousProtocol()
            val persistence = BulbStoragePersistenceAdapter(BulbStorage())
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
            val repository = BulbRepository(
                protocolCore = protocol,
                bulbControl = protocol,
                discovery = protocol,
                persistence = persistence,
                repositoryScope = scope
            )
            runCurrent()

            repository.loadPersistedBulbs()
            repository.addOrUpdateBulb(WizBulb(ip = "192.168.1.10", mac = "AABBCCDDEEFF", alias = "Cocina"))
            repository.setBulbHidden("AABBCCDDEEFF", true)
            runCurrent()

            // The trap Exit path: exitApplication() = exitProcess(0), no further coroutines run.
            repository.close()

            // Reading through a fresh storage instance over the same file = app restart.
            val loaded = FileBulbStorage().loadBulbs()
            assertEquals("Cocina", loaded.single().alias)
            assertEquals(true, loaded.single().isHidden)
        }
    }
}
