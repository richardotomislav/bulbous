package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for [BulbActionsFacade] — the single shared filtering/toggle surface consumed by
 * TileService/ControlsService/Widget (see `android-integration-facade` work item). Uses the same
 * fixture pattern as [BulbRepositoryTest] (real [BulbRepository] backed by the hand-rolled fakes,
 * no mocking library, `repositoryScope` on the test's `StandardTestDispatcher` so the derived
 * `bulbs` StateFlow's `stateIn` collector advances deterministically under `runCurrent()`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BulbActionsFacadeTest {

    private class Fixture(
        val facade: BulbActionsFacade,
        val repository: BulbRepository,
        val protocol: FakeBulbousProtocol,
        val scope: CoroutineScope
    )

    private fun TestScope.newFixture(
        protocol: FakeBulbousProtocol = FakeBulbousProtocol(),
        persistence: FakeBulbPersistence = FakeBulbPersistence()
    ): Fixture {
        val repositoryScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val repository = BulbRepository(
            protocolCore = protocol,
            bulbControl = protocol,
            discovery = protocol,
            persistence = persistence,
            repositoryScope = repositoryScope
        )
        runCurrent()
        return Fixture(BulbActionsFacade(repository), repository, protocol, repositoryScope)
    }

    private fun runFacadeTest(
        protocol: FakeBulbousProtocol = FakeBulbousProtocol(),
        persistence: FakeBulbPersistence = FakeBulbPersistence(),
        block: suspend TestScope.(Fixture) -> Unit
    ) = runTest {
        val fixture = newFixture(protocol, persistence)
        try {
            block(fixture)
        } finally {
            fixture.scope.cancel()
        }
    }

    private fun testBulb(
        mac: String,
        ip: String,
        state: Boolean = false,
        isHidden: Boolean = false,
        homeId: String = "default"
    ) = WizBulb(ip = ip, mac = mac, state = state, isHidden = isHidden, homeId = homeId)

    // ── visibleEntities filtering ─────────────────────────────────────

    @Test
    fun `visibleEntities excludes hidden bulbs`() = runFacadeTest { fixture ->
        val visible = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", isHidden = false)
        val hidden = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", isHidden = true)
        fixture.repository.addBulb(visible)
        fixture.repository.addBulb(hidden)
        runCurrent()

        val entities = fixture.facade.visibleEntities().first()

        assertTrue(entities.any { it.mac == visible.mac })
        assertFalse(entities.any { it.mac == hidden.mac })
    }

    @Test
    fun `visibleEntities excludes bulbs outside the active home`() = runFacadeTest { fixture ->
        val activeHomeBulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", homeId = "default")
        val otherHomeBulb = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", homeId = "other-home")
        fixture.repository.addBulb(activeHomeBulb)
        fixture.repository.addBulb(otherHomeBulb)
        runCurrent()

        val entities = fixture.facade.visibleEntities().first()

        assertTrue(entities.any { it.mac == activeHomeBulb.mac })
        assertFalse(entities.any { it.mac == otherHomeBulb.mac })
    }

    @Test
    fun `visibleEntitiesNow returns the same snapshot as visibleEntities`() = runFacadeTest { fixture ->
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1")
        fixture.repository.addBulb(bulb)
        runCurrent()

        val snapshot = fixture.facade.visibleEntitiesNow()

        assertEquals(listOf(bulb.mac), snapshot.map { it.mac })
    }

    // ── hiddenEntities filtering ───────────────────────────────────────

    @Test
    fun `hiddenEntities returns exactly the hidden bulbs of the active home`() = runFacadeTest { fixture ->
        val hidden = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", isHidden = true)
        val visible = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", isHidden = false)
        val hiddenInAnotherHome = testBulb(
            mac = "CCCCCCCCCCCC",
            ip = "192.168.1.3",
            isHidden = true,
            homeId = "other-home"
        )
        fixture.repository.addBulb(hidden)
        fixture.repository.addBulb(visible)
        fixture.repository.addBulb(hiddenInAnotherHome)
        runCurrent()

        val entities = fixture.facade.hiddenEntities().first()

        assertEquals(listOf(hidden.mac), entities.map { it.mac })
    }

    // ── toggleAllVisible skips hidden ──────────────────────────────────

    @Test
    fun `toggleAllVisible skips hidden bulbs`() = runFacadeTest { fixture ->
        val visible = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, isHidden = false)
        val hidden = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, isHidden = true)
        fixture.repository.addBulb(visible)
        fixture.repository.addBulb(hidden)
        runCurrent()

        val result = fixture.facade.toggleAllVisible()
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.protocol.turnOnCalls.any { it.first == visible.ip })
        assertFalse(fixture.protocol.turnOnCalls.any { it.first == hidden.ip })
        assertEquals(true, fixture.repository.bulbs.value.first { it.mac == visible.mac }.state)
        assertEquals(false, fixture.repository.bulbs.value.first { it.mac == hidden.mac }.state)
    }

    // ── toggleEntity delegates to repository ──────────────────────────

    @Test
    fun `toggleEntity toggles a single bulb by mac`() = runFacadeTest { fixture ->
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.facade.toggleEntity(bulb.mac)
        runCurrent()

        assertTrue(result.isSuccess)
        assertEquals(true, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
    }

    @Test
    fun `toggleEntity refuses a snapshot of a bulb hidden since it was taken`() = runFacadeTest { fixture ->
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        fixture.repository.addBulb(bulb)
        runCurrent()
        // The tile dialog / widget row took its snapshot here; the bulb is hidden before the tap
        // lands, which must not reach the protocol.
        fixture.repository.setBulbHidden(bulb.mac, true)
        runCurrent()

        val result = fixture.facade.toggleEntity(bulb.mac)
        runCurrent()

        assertTrue(result.isFailure)
        assertTrue(fixture.protocol.turnOnCalls.isEmpty(), "no turn-on traffic for a hidden bulb")
        assertTrue(fixture.protocol.turnOffCalls.isEmpty(), "no turn-off traffic for a hidden bulb")
        assertEquals(false, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
    }

    @Test
    fun `toggleEntity refuses a snapshot from a home that is no longer active`() = runFacadeTest { fixture ->
        val otherHomeBulb = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", homeId = "other-home")
        fixture.repository.addBulb(otherHomeBulb)
        runCurrent()

        val result = fixture.facade.toggleEntity(otherHomeBulb.mac)
        runCurrent()

        assertTrue(result.isFailure)
        assertTrue(fixture.protocol.turnOnCalls.isEmpty())
        assertTrue(fixture.protocol.turnOffCalls.isEmpty())
    }

    // ── Rooms with no members are not offered ─────────────────────────

    @Test
    fun `visibleEntities excludes a Room left with no members`() = runFacadeTest { fixture ->
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1")
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf(bulb.mac))
        fixture.repository.createRoom(name = "Comedor", bulbMacs = emptyList())
        runCurrent()
        val rooms = fixture.repository.settings.value.rooms
        val cocinaId = rooms.first { it.name == "Cocina" }.id
        val comedorId = rooms.first { it.name == "Comedor" }.id

        val entities = fixture.facade.visibleEntitiesNow()

        assertTrue(entities.any { it.mac == cocinaId }, "a Room with members stays listed")
        assertFalse(entities.any { it.mac == comedorId }, "a member-less Room has nothing to command")
        assertTrue(entities.any { it.mac == bulb.mac })

        // ...and it comes back the moment it has a member again.
        fixture.repository.assignBulbsToRoom(comedorId, listOf(bulb.mac))
        runCurrent()
        assertTrue(fixture.facade.visibleEntitiesNow().any { it.mac == comedorId })
    }

    // ── awaitReady ──────────────────────────────────────────────────────

    @Test
    fun `awaitReady suspends until repository initialization completes`() = runFacadeTest { fixture ->
        assertFalse(fixture.repository.isInitialized.value)

        fixture.repository.loadPersistedBulbs()
        runCurrent()
        fixture.facade.awaitReady()

        assertTrue(fixture.repository.isInitialized.value)
    }
}
