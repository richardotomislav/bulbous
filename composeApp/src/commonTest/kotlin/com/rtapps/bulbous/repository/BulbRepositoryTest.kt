package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.repository.backup.BackupService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for [BulbRepository] state transitions: persistence round-trip, optimistic
 * toggle + rollback, room fanout, and hidden-bulb filtering in [BulbRepository.toggleAll].
 *
 * Uses hand-rolled fakes ([FakeBulbousProtocol], [FakeBulbPersistence]) injected via
 * [BulbRepository]'s existing 3-interface + persistence + scope constructor — no mocking
 * library, per project testing standards.
 *
 * The repository's `init` block starts an infinite Wi-Fi home-detection loop
 * (`while (true) { ... ; delay(20000) }`) and a debounced persistence writer on the injected
 * `repositoryScope`, plus the derived `bulbs` StateFlow's `stateIn(repositoryScope, Eagerly, ...)`
 * collector. Two things matter for this to work under `kotlinx-coroutines-test`:
 *
 * 1. `repositoryScope` uses a [StandardTestDispatcher] that shares this test's `testScheduler`
 *    (NOT `UnconfinedTestDispatcher`) — [runCurrent] is called after every state-mutating
 *    repository call to flush the `stateIn` collector's pending emission, without ever
 *    advancing virtual time far enough to fire the home-detection loop's `delay(20000)`.
 * 2. `repositoryScope` MUST be cancelled before `runTest`'s block returns, in a `finally` block
 *    (see [runRepositoryTest]) — NOT just as the last statement of the test body. `runTest`
 *    implicitly calls `advanceUntilIdle()` on completion; since `repositoryScope` shares the
 *    same `testScheduler`, any assertion failure that skips a trailing "close the scope" call
 *    leaves the infinite home-detection loop registered on that scheduler, and
 *    `advanceUntilIdle()` spins forever re-triggering its `delay(20000)` (confirmed via thread
 *    dump: `TestCoroutineScheduler.advanceUntilIdleOr` pegged at high CPU, `elapsed` growing
 *    unbounded, stuck at the failing test's `runTest` call).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BulbRepositoryTest {

    private class Fixture(
        val repository: BulbRepository,
        val protocol: FakeBulbousProtocol,
        val persistence: FakeBulbPersistence,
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
            repositoryScope = repositoryScope,
            // The test bulbs live on 192.168.1.x; pinning the phone's own network keeps the
            // reachability gate from reading the machine's real interfaces.
            localAddresses = { listOf("192.168.1.5") }
        )
        // Let the eager `stateIn` collector (and other init-block launches) reach their first
        // suspension point before the test body starts asserting against `repository.bulbs`.
        runCurrent()
        return Fixture(repository, protocol, persistence, repositoryScope)
    }

    /**
     * Runs [block] with a fresh [Fixture], guaranteeing `fixture.scope.cancel()` happens even if
     * an assertion inside [block] throws — required so `runTest`'s implicit `advanceUntilIdle()`
     * never has to drain the repository's infinite home-detection loop. See class doc.
     */
    private fun runRepositoryTest(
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
        mac: String = "AABBCCDDEEFF",
        ip: String = "192.168.1.10",
        state: Boolean = false,
        dimming: Int = 100,
        isHidden: Boolean = false,
        homeId: String = "default"
    ) = WizBulb(ip = ip, mac = mac, state = state, dimming = dimming, isHidden = isHidden, homeId = homeId)

    // ── loadPersistedBulbs ───────────────────────────────────────────

    @Test
    fun `loadPersistedBulbs restores bulbs from persistence`() {
        val persistence = FakeBulbPersistence()
        val bulb = testBulb(mac = "AA:BB:CC:DD:EE:FF", state = true, dimming = 42)
        persistence.seedBulbs(listOf(bulb))
        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            val loaded = fixture.repository.bulbs.value
            assertEquals(1, loaded.size)
            assertEquals("AA:BB:CC:DD:EE:FF", loaded[0].mac)
            assertEquals(true, loaded[0].state)
            assertEquals(42, loaded[0].dimming)
        }
    }

    @Test
    fun `loadPersistedBulbs marks isInitialized true after completion`() = runRepositoryTest { fixture ->
        assertFalse(fixture.repository.isInitialized.value)
        fixture.repository.loadPersistedBulbs()
        runCurrent()
        assertTrue(fixture.repository.isInitialized.value)
    }

    @Test
    fun `loadPersistedBulbs restores settings alongside bulbs`() {
        val persistence = FakeBulbPersistence()
        persistence.seedSettings(AppSettings(activeHomeId = "home-2"))
        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            assertEquals("home-2", fixture.repository.settings.value.activeHomeId)
        }
    }

    // ── toggleBulb optimistic update + rollback ─────────────────────

    @Test
    fun `toggleBulb applies optimistic update immediately before protocol responds`() = runRepositoryTest { fixture ->
        val bulb = testBulb(state = false)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.repository.toggleBulb(bulb.mac)
        runCurrent()

        assertTrue(result.isSuccess)
        assertEquals(true, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
        assertEquals(listOf(bulb.ip to bulb.dimming), fixture.protocol.turnOnCalls)
    }

    @Test
    fun `toggleBulb rolls back optimistic state on network failure`() = runRepositoryTest { fixture ->
        val bulb = testBulb(state = false)
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.protocol.failControlCalls = true

        val result = fixture.repository.toggleBulb(bulb.mac)
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(false, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
    }

    @Test
    fun `toggleBulb rolls back to on state when turning off fails`() = runRepositoryTest { fixture ->
        val bulb = testBulb(state = true)
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.protocol.failControlCalls = true

        val result = fixture.repository.toggleBulb(bulb.mac)
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(true, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
        assertEquals(listOf(bulb.ip), fixture.protocol.turnOffCalls)
    }

    @Test
    fun `toggleBulb returns failure for unknown mac`() = runRepositoryTest { fixture ->
        val result = fixture.repository.toggleBulb("unknown-mac")
        runCurrent()

        assertTrue(result.isFailure)
    }

    // ── room toggle fanout ──────────────────────────────────────────

    @Test
    fun `toggleBulb on room fans out to member bulbs`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false)
        // addBulb fires a proactive background refresh; seed the fake so it succeeds and the
        // bulb stays marked online (a failed refresh would flip isOnline to false, which the
        // room-fanout filter checks).
        protocol.refreshableByMac[bulbA.mac] = bulbA
        protocol.refreshableByMac[bulbB.mac] = bulbB

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()

            fixture.repository.createRoom(name = "Living Room", bulbMacs = listOf(bulbA.mac, bulbB.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            val result = fixture.repository.toggleBulb(roomId)
            runCurrent()

            assertTrue(result.isSuccess)
            assertTrue(fixture.protocol.turnOnCalls.map { it.first }.containsAll(listOf(bulbA.ip, bulbB.ip)))
        }
    }

    @Test
    fun `room toggle skips offline members`() = runRepositoryTest { fixture ->
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        fixture.repository.addBulb(bulbA)
        runCurrent()
        // Force bulb offline
        fixture.repository.updateBulb(bulbA.mac) { it.copy(isOnline = false) }
        runCurrent()

        fixture.repository.createRoom(name = "Solo", bulbMacs = listOf(bulbA.mac))
        runCurrent()
        val roomId = fixture.repository.settings.value.rooms.first().id

        val result = fixture.repository.toggleBulb(roomId)
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.protocol.turnOnCalls.isEmpty())
    }

    @Test
    fun `room toggle fails when room id not found`() = runRepositoryTest { fixture ->
        val result = fixture.repository.toggleBulb("room_does_not_exist")
        runCurrent()

        assertTrue(result.isFailure)
    }

    // ── applyToRoomOrBulb aggregation semantics ──────────────────────
    // (success if AT LEAST ONE member succeeds; failure only if EVERY member fails)

    @Test
    fun `room control succeeds when only some members fail`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false)
        protocol.refreshableByMac[bulbA.mac] = bulbA
        protocol.refreshableByMac[bulbB.mac] = bulbB
        // Only bulbB's control calls fail; bulbA should still succeed.
        protocol.failControlForIp.add(bulbB.ip)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()

            fixture.repository.createRoom(name = "Mixed", bulbMacs = listOf(bulbA.mac, bulbB.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            val result = fixture.repository.toggleBulb(roomId)
            runCurrent()

            assertTrue(result.isSuccess, "Room op should succeed when at least one member succeeds")
            assertTrue(fixture.protocol.turnOnCalls.any { it.first == bulbA.ip })
            assertTrue(fixture.protocol.turnOnCalls.any { it.first == bulbB.ip })
        }
    }

    @Test
    fun `room control fails only when every member fails`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false)
        protocol.refreshableByMac[bulbA.mac] = bulbA
        protocol.refreshableByMac[bulbB.mac] = bulbB

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()

            fixture.repository.createRoom(name = "AllFail", bulbMacs = listOf(bulbA.mac, bulbB.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            // Fail every member AFTER room creation/addBulb (which also issue control-adjacent calls).
            fixture.protocol.failControlCalls = true

            val result = fixture.repository.toggleBulb(roomId)
            runCurrent()

            assertTrue(result.isFailure, "Room op should fail only when every member fails")
        }
    }

    @Test
    fun `room setBrightness fanout resolves members once and applies to all online physical members`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", dimming = 50)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", dimming = 50)
        protocol.refreshableByMac[bulbA.mac] = bulbA
        protocol.refreshableByMac[bulbB.mac] = bulbB

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()

            fixture.repository.createRoom(name = "Brightness", bulbMacs = listOf(bulbA.mac, bulbB.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            val result = fixture.repository.setBrightness(roomId, 80)
            runCurrent()

            assertTrue(result.isSuccess)
            assertTrue(fixture.protocol.setBrightnessCalls.contains(bulbA.ip to 80))
            assertTrue(fixture.protocol.setBrightnessCalls.contains(bulbB.ip to 80))
            assertEquals(80, fixture.repository.bulbs.value.first { it.mac == bulbA.mac }.dimming)
            assertEquals(80, fixture.repository.bulbs.value.first { it.mac == bulbB.mac }.dimming)
        }
    }

    // ── Room visibility: hidden members (spec story 13) ──────────────
    // A hidden bulb must not appear in any surface, and a Room card is one: neither its aggregate
    // may reflect a hidden member nor a Room command may reach one.

    @Test
    fun `Room virtual bulb ignores a hidden member's state and brightness`() {
        val protocol = FakeBulbousProtocol()
        val visible = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, dimming = 100)
        val hidden = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = true, dimming = 10, isHidden = true)
        protocol.refreshableByMac[visible.mac] = visible
        protocol.refreshableByMac[hidden.mac] = hidden

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(visible)
            fixture.repository.addBulb(hidden)
            runCurrent()
            fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf(visible.mac, hidden.mac))
            runCurrent()

            val roomId = fixture.repository.settings.value.rooms.first().id
            val roomBulb = fixture.repository.bulbs.value.first { it.mac == roomId }
            assertEquals(false, roomBulb.state, "a hidden member being on must not light the Room card")
            assertEquals(100, roomBulb.dimming, "brightness must average over the visible members only")
        }
    }

    @Test
    fun `Room command fanout skips hidden members`() {
        val protocol = FakeBulbousProtocol()
        val visible = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val hidden = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, isHidden = true)
        protocol.refreshableByMac[visible.mac] = visible
        protocol.refreshableByMac[hidden.mac] = hidden

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(visible)
            fixture.repository.addBulb(hidden)
            runCurrent()
            fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf(visible.mac, hidden.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            val result = fixture.repository.toggleBulb(roomId)
            runCurrent()

            assertTrue(result.isSuccess)
            assertTrue(fixture.protocol.turnOnCalls.any { it.first == visible.ip })
            assertFalse(fixture.protocol.turnOnCalls.any { it.first == hidden.ip }, "a hidden member must not be commanded")
        }
    }

    // ── Room CRUD (repository seam) ──────────────────────────────────

    @Test
    fun `createRoom assigns member bulbs and exposes the Room as a virtual bulb`() = runRepositoryTest { fixture ->
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1")
        fixture.repository.addBulb(bulbA)
        runCurrent()

        val result = fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf(bulbA.mac))
        runCurrent()

        assertTrue(result.isSuccess)
        val room = fixture.repository.settings.value.rooms.single()
        assertTrue(room.id.startsWith(WizBulb.ROOM_MAC_PREFIX), "Room id must use the Rooms mac prefix")
        assertEquals("Cocina", room.name)
        assertEquals(listOf(bulbA.mac), room.bulbMacs)
        val virtualBulb = fixture.repository.bulbs.value.single { it.isRoom }
        assertEquals(room.id, virtualBulb.mac)
        assertEquals("Cocina", virtualBulb.alias)
    }

    @Test
    fun `two Rooms created back to back get distinct ids`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = emptyList())
        fixture.repository.createRoom(name = "Comedor", bulbMacs = emptyList())
        runCurrent()

        val ids = fixture.repository.settings.value.rooms.map { it.id }
        assertEquals(2, ids.toSet().size, "Room ids must stay unique: $ids")
    }

    @Test
    fun `creating a Room takes its bulbs away from the Room that held them`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        runCurrent()
        val firstRoomId = fixture.repository.settings.value.rooms.single().id

        fixture.repository.createRoom(name = "Comedor", bulbMacs = listOf("AAAAAAAAAAAA"))
        runCurrent()

        val rooms = fixture.repository.settings.value.rooms
        assertEquals(emptyList(), rooms.first { it.id == firstRoomId }.bulbMacs)
        assertEquals(listOf("AAAAAAAAAAAA"), rooms.first { it.name == "Comedor" }.bulbMacs)
    }

    @Test
    fun `assignBulbsToRoom replaces membership and takes those bulbs from other Rooms`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA", "BBBBBBBBBBBB"))
        fixture.repository.createRoom(name = "Comedor", bulbMacs = emptyList())
        runCurrent()
        val rooms = fixture.repository.settings.value.rooms
        val cocinaId = rooms.first { it.name == "Cocina" }.id
        val comedorId = rooms.first { it.name == "Comedor" }.id

        val result = fixture.repository.assignBulbsToRoom(comedorId, listOf("BBBBBBBBBBBB"))
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.settings.value.rooms
        assertEquals(listOf("AAAAAAAAAAAA"), updated.first { it.id == cocinaId }.bulbMacs)
        assertEquals(listOf("BBBBBBBBBBBB"), updated.first { it.id == comedorId }.bulbMacs)
    }

    @Test
    fun `renameRoom renames the Room and its virtual bulb`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = emptyList())
        runCurrent()
        val roomId = fixture.repository.settings.value.rooms.single().id

        val result = fixture.repository.renameRoom(roomId, "Comedor")
        runCurrent()

        assertTrue(result.isSuccess)
        assertEquals("Comedor", fixture.repository.settings.value.rooms.single().name)
        assertEquals("Comedor", fixture.repository.bulbs.value.single { it.mac == roomId }.alias)
    }

    @Test
    fun `renameRoom and assignBulbsToRoom fail for an unknown Room`() = runRepositoryTest { fixture ->
        assertTrue(fixture.repository.renameRoom("room_unknown", "Comedor").isFailure)
        assertTrue(fixture.repository.assignBulbsToRoom("room_unknown", listOf("AAAAAAAAAAAA")).isFailure)
        assertTrue(fixture.repository.settings.value.rooms.isEmpty())
    }

    @Test
    fun `setBulbRoom takes the bulb out of the Room that held it`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        fixture.repository.createRoom(name = "Comedor", bulbMacs = emptyList())
        runCurrent()
        val rooms = fixture.repository.settings.value.rooms
        val cocinaId = rooms.first { it.name == "Cocina" }.id
        val comedorId = rooms.first { it.name == "Comedor" }.id

        val result = fixture.repository.setBulbRoom("AAAAAAAAAAAA", comedorId)
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.settings.value.rooms
        assertEquals(emptyList(), updated.first { it.id == cocinaId }.bulbMacs)
        assertEquals(listOf("AAAAAAAAAAAA"), updated.first { it.id == comedorId }.bulbMacs)
    }

    @Test
    fun `setBulbRoom null empties the Rooms and succeeds when no Room holds the bulb`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        runCurrent()
        val cocinaId = fixture.repository.settings.value.rooms.single().id

        val result = fixture.repository.setBulbRoom("AAAAAAAAAAAA", null)
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.repository.settings.value.rooms.all { it.bulbMacs.isEmpty() })
        assertEquals(emptyList(), fixture.repository.settings.value.rooms.first { it.id == cocinaId }.bulbMacs)
        assertTrue(fixture.repository.setBulbRoom("AAAAAAAAAAAA", null).isSuccess)
    }

    @Test
    fun `setBulbRoom fails for an unknown Room and changes nothing`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        runCurrent()
        val before = fixture.repository.settings.value.rooms

        val result = fixture.repository.setBulbRoom("AAAAAAAAAAAA", "room_unknown")
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(before, fixture.repository.settings.value.rooms)
    }

    @Test
    fun `updateRoom renames, re-icons and reassigns membership in one call`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        fixture.repository.createRoom(name = "Comedor", bulbMacs = listOf("BBBBBBBBBBBB"))
        runCurrent()
        val rooms = fixture.repository.settings.value.rooms
        val cocinaId = rooms.first { it.name == "Cocina" }.id
        val comedorId = rooms.first { it.name == "Comedor" }.id

        val result = fixture.repository.updateRoom(
            roomId = cocinaId,
            name = "Cocina nueva",
            iconType = BulbIconType.STRIP,
            bulbMacs = listOf("BBBBBBBBBBBB")
        )
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.settings.value.rooms
        val cocina = updated.first { it.id == cocinaId }
        assertEquals("Cocina nueva", cocina.name)
        assertEquals(BulbIconType.STRIP, cocina.iconType)
        assertEquals(listOf("BBBBBBBBBBBB"), cocina.bulbMacs)
        assertEquals(emptyList(), updated.first { it.id == comedorId }.bulbMacs)
        assertEquals("Cocina nueva", fixture.repository.bulbs.value.single { it.mac == cocinaId }.alias)
    }

    @Test
    fun `updateRoom fails for an unknown Room and changes nothing`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf("AAAAAAAAAAAA"))
        runCurrent()
        val before = fixture.repository.settings.value.rooms

        val result = fixture.repository.updateRoom(
            roomId = "room_unknown",
            name = "Comedor",
            iconType = BulbIconType.CEILING,
            bulbMacs = listOf("BBBBBBBBBBBB")
        )
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(before, fixture.repository.settings.value.rooms)
    }

    @Test
    fun `deleteRoom removes the Room and its virtual bulb`() = runRepositoryTest { fixture ->
        fixture.repository.createRoom(name = "Cocina", bulbMacs = emptyList())
        runCurrent()
        val roomId = fixture.repository.settings.value.rooms.single().id

        val result = fixture.repository.deleteRoom(roomId)
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.repository.settings.value.rooms.isEmpty())
        assertTrue(fixture.repository.bulbs.value.none { it.mac == roomId })
    }

    // ── withOptimisticUpdate exact-snapshot rollback ──────────────────

    @Test
    fun `setBrightness rollback restores the exact prior snapshot, not just the changed field`() = runRepositoryTest { fixture ->
        // Bulb has several fields set; only dimming should change optimistically, and on failure
        // the ENTIRE bulb (all fields) should be restored to the pre-call snapshot.
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 42)
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.repository.setAlias(bulb.mac, "Custom Name")
        runCurrent()
        val snapshotBefore = fixture.repository.bulbs.value.first { it.mac == bulb.mac }

        fixture.protocol.failControlCalls = true
        val result = fixture.repository.setBrightness(bulb.mac, 99)
        runCurrent()

        assertTrue(result.isFailure)
        val afterRollback = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        assertEquals(snapshotBefore, afterRollback, "Rollback must restore the exact prior snapshot")
    }

    @Test
    fun `setColor rollback restores prior color and dimming together`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 60)
        fixture.repository.addBulb(bulb)
        runCurrent()

        fixture.protocol.failControlCalls = true
        val result = fixture.repository.setColor(bulb.mac, 10, 20, 30, dimming = 70)
        runCurrent()

        assertTrue(result.isFailure)
        val afterRollback = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        assertEquals(bulb.r, afterRollback.r)
        assertEquals(bulb.g, afterRollback.g)
        assertEquals(bulb.b, afterRollback.b)
        assertEquals(bulb.dimming, afterRollback.dimming)
    }

    @Test
    fun `setTemperature succeeds and does not roll back when protocol succeeds`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 50)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.repository.setTemperature(bulb.mac, 4000, dimming = 65)
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        assertEquals(4000, updated.temp)
        assertEquals(65, updated.dimming)
    }

    // ── capability clamps and refused writes (ticket #20) ────────────

    @Test
    fun `setTemperature clamps into the bulb's reported kelvin window before sending`() = runRepositoryTest { fixture ->
        // The bulb reports 2700-6500: a request for 2200 must not go out raw.
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 50)
            .copy(cctRange = listOf(2700, 2700, 6500, 6500))
        fixture.repository.addBulb(bulb)
        runCurrent()

        fixture.repository.setTemperature(bulb.mac, 2200, dimming = 50)
        runCurrent()

        assertEquals(listOf(Triple(bulb.ip, 2700, 50)), fixture.protocol.setTemperatureCalls)
        assertEquals(2700, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.temp)
    }

    @Test
    fun `setBrightness clamps into the protocol's dimming window before sending`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true)
        fixture.repository.addBulb(bulb)
        runCurrent()

        fixture.repository.setBrightness(bulb.mac, WizConstants.MIN_DIMMING - 6)
        runCurrent()

        assertEquals(listOf(bulb.ip to WizConstants.MIN_DIMMING), fixture.protocol.setBrightnessCalls)
        assertEquals(WizConstants.MIN_DIMMING, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.dimming)
    }

    @Test
    fun `write refused with -32602 surfaces as the permissions message and rolls back`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 42)
        fixture.repository.addBulb(bulb)
        runCurrent()
        val before = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        fixture.protocol.localControlRefusedForIp += bulb.ip

        val result = fixture.repository.setBrightness(bulb.mac, 60)
        runCurrent()

        val failure = result.exceptionOrNull()
        assertTrue(
            failure is WizError.LocalControlRestrictedError,
            "-32602 on a value this app clamped is a permissions failure, not a generic one: $failure"
        )
        // The user-visible sentence is the localized resource the UI picks by this type
        // (error_local_control_restricted, see ErrorSurface): the failure itself carries no
        // hardcoded English text.
        assertNull(failure.message)
        assertEquals(before, fixture.repository.bulbs.value.first { it.mac == bulb.mac })
    }

    @Test
    fun `room's virtual bulb carries the union of its members' kelvin windows`() = runRepositoryTest { fixture ->
        val warmOnly = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true)
            .copy(cctRange = listOf(2700, 2700, 6500, 6500))
        val extended = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = true)
            .copy(cctRange = listOf(2200, 2700, 6500, 6500))
        fixture.repository.addBulb(warmOnly)
        fixture.repository.addBulb(extended)
        runCurrent()
        fixture.repository.createRoom(name = "Mixed", bulbMacs = listOf(warmOnly.mac, extended.mac))
        runCurrent()

        val room = fixture.repository.bulbs.value.first { it.isRoom }

        assertEquals(2200..6500, room.capability.tempRange)
    }

    @Test
    fun `turnOn applies optimistic state before the protocol responds`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = false, dimming = 80)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.repository.turnOn(bulb.mac, 30)
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        assertEquals(true, updated.state)
        assertEquals(30, updated.dimming)
        assertEquals(listOf(bulb.ip to 30), fixture.protocol.turnOnCalls)
    }

    @Test
    fun `turnOn rollback restores the exact prior snapshot when the protocol fails`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = false, dimming = 80)
        fixture.repository.addBulb(bulb)
        runCurrent()
        val snapshotBefore = fixture.repository.bulbs.value.first { it.mac == bulb.mac }

        fixture.protocol.failControlCalls = true
        val result = fixture.repository.turnOn(bulb.mac, 30)
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(snapshotBefore, fixture.repository.bulbs.value.first { it.mac == bulb.mac })
    }

    @Test
    fun `turnOff rolls the exact prior snapshot back on failure`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 60)
        fixture.repository.addBulb(bulb)
        runCurrent()
        val snapshotBefore = fixture.repository.bulbs.value.first { it.mac == bulb.mac }

        fixture.protocol.failControlCalls = true
        val result = fixture.repository.turnOff(bulb.mac)
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(listOf(bulb.ip), fixture.protocol.turnOffCalls)
        assertEquals(snapshotBefore, fixture.repository.bulbs.value.first { it.mac == bulb.mac })
    }

    @Test
    fun `turnOff keeps the optimistic off state when the protocol succeeds`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 60)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.repository.turnOff(bulb.mac)
        runCurrent()

        assertTrue(result.isSuccess)
        val updated = fixture.repository.bulbs.value.first { it.mac == bulb.mac }
        assertEquals(false, updated.state)
        assertEquals(60, updated.dimming)
        assertEquals(listOf(bulb.ip), fixture.protocol.turnOffCalls)
    }

    @Test
    fun `setScene applies optimistic sceneId and rolls it back on failure`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 60)
        fixture.repository.addBulb(bulb)
        runCurrent()

        fixture.protocol.failControlCalls = true
        val result = fixture.repository.setScene(bulb.mac, 14)
        runCurrent()

        assertTrue(result.isFailure)
        assertEquals(listOf(bulb.ip to 14), fixture.protocol.setSceneCalls)
        assertEquals(0, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.sceneId)
    }

    @Test
    fun `setScene keeps the new sceneId when the protocol succeeds`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 60)
        fixture.repository.addBulb(bulb)
        runCurrent()

        val result = fixture.repository.setScene(bulb.mac, 14)
        runCurrent()

        assertTrue(result.isSuccess)
        assertEquals(14, fixture.repository.bulbs.value.first { it.mac == bulb.mac }.sceneId)
    }

    // ── toggleAll hidden-bulb filtering ──────────────────────────────

    @Test
    fun `toggleAll skips hidden bulbs`() = runRepositoryTest { fixture ->
        val visibleBulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, isHidden = false)
        val hiddenBulb = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, isHidden = true)
        fixture.repository.addBulb(visibleBulb)
        fixture.repository.addBulb(hiddenBulb)
        runCurrent()

        val result = fixture.repository.toggleAll()
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.protocol.turnOnCalls.any { it.first == visibleBulb.ip })
        assertFalse(fixture.protocol.turnOnCalls.any { it.first == hiddenBulb.ip })
        // State only flips for the visible bulb
        assertEquals(true, fixture.repository.bulbs.value.first { it.mac == visibleBulb.mac }.state)
        assertEquals(false, fixture.repository.bulbs.value.first { it.mac == hiddenBulb.mac }.state)
    }

    @Test
    fun `toggleAll with explicit target state turns all visible bulbs off`() = runRepositoryTest { fixture ->
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = true)
        fixture.repository.addBulb(bulbA)
        fixture.repository.addBulb(bulbB)
        runCurrent()

        val result = fixture.repository.toggleAll(targetState = false)
        runCurrent()

        assertTrue(result.isSuccess)
        assertEquals(listOf(bulbA.ip, bulbB.ip).sorted(), fixture.protocol.turnOffCalls.sorted())
        assertTrue(fixture.repository.bulbs.value.all { !it.state })
    }

    @Test
    fun `toggleAll only affects bulbs in the active home`() = runRepositoryTest { fixture ->
        val homeABulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, homeId = "default")
        val homeBBulb = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, homeId = "other-home")
        fixture.repository.addBulb(homeABulb)
        fixture.repository.addBulb(homeBBulb)
        runCurrent()

        val result = fixture.repository.toggleAll()
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.protocol.turnOnCalls.any { it.first == homeABulb.ip })
        assertFalse(fixture.protocol.turnOnCalls.any { it.first == homeBBulb.ip })
    }

    // ── discoverByMac ────────────────────────────────────────────────

    @Test
    fun `discoverByMac adds found bulb without deadlocking repository mutex`() = runRepositoryTest { fixture ->
        // Regression guard: DiscoveryCoordinator.discoverByMac once held the repository mutex
        // while invoking the addBulb callback, which locks the same non-reentrant mutex —
        // a guaranteed deadlock on every successful discovery. This test hangs (runTest
        // timeout) if that pattern ever returns.
        val bulb = testBulb(mac = "NEWMAC001122", ip = "192.168.1.99")
        fixture.protocol.discoverableByMac[bulb.mac] = bulb
        fixture.protocol.refreshableByMac[bulb.mac] = bulb

        val result = fixture.repository.discoverByMac(bulb.mac)
        runCurrent()

        assertTrue(result.isSuccess)
        assertTrue(fixture.repository.bulbs.value.any { it.mac == bulb.mac })
    }

    // ── refresh economics (run-028) ──────────────────────────────────

    // addBulb proactively refreshes the new bulb once (BulbCrudOperations) — every test below
    // seeds the fake BEFORE adding so that refresh succeeds, then clears the recorder /
    // flushes the debounce so assertions only see the explicit refresh under test.
    private suspend fun TestScope.addAndSettle(fixture: Fixture, bulb: WizBulb) {
        fixture.protocol.refreshableByMac[bulb.mac] = bulb
        fixture.repository.addBulb(bulb)
        advanceTimeBy(1500)
        runCurrent()
        fixture.protocol.refreshCapabilityRequests.clear()
    }

    @Test
    fun `refreshBulb skips the capability fetch once moduleName and the kelvin window are known`() = runRepositoryTest { fixture ->
        val bulb = testBulb().copy(
            moduleName = "ESP01_SHRGB_03",
            cctRange = listOf(2200, 2700, 6500, 6500),
            isOnline = true
        )
        addAndSettle(fixture, bulb)

        fixture.repository.refreshBulb(bulb.mac)

        assertEquals(listOf(bulb.mac to false), fixture.protocol.refreshCapabilityRequests)
    }

    @Test
    fun `refreshBulb requests capabilities when moduleName unknown`() = runRepositoryTest { fixture ->
        val bulb = testBulb().copy(moduleName = null, isOnline = true)
        addAndSettle(fixture, bulb)

        fixture.repository.refreshBulb(bulb.mac)

        assertEquals(listOf(bulb.mac to true), fixture.protocol.refreshCapabilityRequests)
    }

    @Test
    fun `refreshBulb requests capabilities when the kelvin window is still unknown`() = runRepositoryTest { fixture ->
        // A bulb stored before this app knew where the range lives has a moduleName but no range;
        // without re-asking, the temperature ramp would keep offering the protocol's full window.
        val bulb = testBulb().copy(moduleName = "ESP03_SHTW1C_01", cctRange = null, isOnline = true)
        addAndSettle(fixture, bulb)

        fixture.repository.refreshBulb(bulb.mac)

        assertEquals(listOf(bulb.mac to true), fixture.protocol.refreshCapabilityRequests)
    }

    @Test
    fun `refreshBulb with unchanged state skips debounced persistence write`() = runRepositoryTest { fixture ->
        val bulb = testBulb().copy(moduleName = "ESP01", isOnline = true)
        addAndSettle(fixture, bulb)
        val baseline = fixture.persistence.saveAllBulbsCallCount

        fixture.repository.refreshBulb(bulb.mac)
        advanceTimeBy(1500)
        runCurrent()

        assertEquals(baseline, fixture.persistence.saveAllBulbsCallCount)
    }

    @Test
    fun `refreshBulb with changed state triggers debounced persistence write`() = runRepositoryTest { fixture ->
        val bulb = testBulb().copy(moduleName = "ESP01", isOnline = true)
        addAndSettle(fixture, bulb)
        val baseline = fixture.persistence.saveAllBulbsCallCount

        fixture.protocol.refreshableByMac[bulb.mac] = bulb.copy(dimming = 42)
        fixture.repository.refreshBulb(bulb.mac)
        advanceTimeBy(1500)
        runCurrent()

        assertEquals(baseline + 1, fixture.persistence.saveAllBulbsCallCount)
    }

    // ── close = flush-on-exit (ticket #4) ────────────────────────────

    @Test
    fun `close flushes pending bulb changes to persistence`() = runRepositoryTest { fixture ->
        val bulb = testBulb(mac = "AABBCCDDEEFF")
        fixture.repository.loadPersistedBulbs()
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.repository.setBulbHidden(bulb.mac, true)
        runCurrent()

        // No virtual-time advance: the 1s debounced write has not fired. Closing the repository
        // (the desktop tray Exit path) must flush the change instead of losing the window.
        fixture.repository.close()

        val persisted = fixture.persistence.loadAllBulbs().getOrThrow()
        assertEquals(true, persisted.first { it.mac == bulb.mac }.isHidden)
    }

    @Test
    fun `hidden flag and Room membership survive a repository restart`() {
        val persistence = FakeBulbPersistence()
        val bulb = testBulb(mac = "AABBCCDDEEFF", ip = "192.168.1.10")

        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            fixture.repository.addBulb(bulb)
            runCurrent()
            fixture.repository.setBulbHidden(bulb.mac, true)
            fixture.repository.createRoom(name = "Sala", bulbMacs = listOf(bulb.mac))
            runCurrent()
            fixture.repository.close()
        }

        // A fresh repository over the same persisted store = app restart.
        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            val restored = fixture.repository.bulbs.value.first { !it.isRoom }
            assertEquals(bulb.mac, restored.mac)
            assertEquals(true, restored.isHidden)
            val room = fixture.repository.settings.value.rooms.single()
            assertEquals(listOf(bulb.mac), room.bulbMacs)
            assertTrue(fixture.repository.bulbs.value.any { it.isRoom && it.mac == room.id })
        }
    }

    // ── discovery merge (ticket #4) ──────────────────────────────────

    @Test
    fun `discover preserves metadata for a known bulb missing the broadcast`() {
        val protocol = FakeBulbousProtocol()
        val persistence = FakeBulbPersistence()
        val known = testBulb(mac = "AABBCCDDEEFF", ip = "192.168.1.10").copy(
            alias = "Cocina",
            homeId = "home-2",
            isOnline = false
        )
        persistence.seedBulbs(listOf(known))
        protocol.discoveredBulbs = listOf(
            WizBulb(ip = "192.168.1.99", mac = "112233445566", state = true, dimming = 80)
        )

        runRepositoryTest(protocol = protocol, persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            fixture.repository.discoverBulbs()
            runCurrent()

            val kept = fixture.repository.bulbs.value.first { it.mac == known.mac }
            assertEquals("Cocina", kept.alias)
            assertEquals("home-2", kept.homeId)
            assertTrue(fixture.repository.bulbs.value.any { it.mac == "112233445566" })
        }
    }

    // ── settings serialization (single write path) ───────────────────

    @Test
    fun `settings update waits for the in-flight one and both land`() {
        val persistence = FakeBulbPersistence()
        val firstSaveEntered = CompletableDeferred<Unit>()
        val releaseFirstSave = CompletableDeferred<Unit>()
        // Park every settings write until the test releases it; the first update therefore sits
        // inside persistence (holding the settings lock) while the second update is issued.
        persistence.beforeSaveSettings = {
            firstSaveEntered.complete(Unit)
            releaseFirstSave.await()
        }

        runRepositoryTest(persistence = persistence) { fixture ->
            val transformsRun = mutableListOf<String>()
            val first = launch {
                fixture.repository.updateSettings { settings ->
                    transformsRun += "first"
                    settings.copy(autoSwitchHome = true)
                }
            }
            runCurrent()
            assertTrue(firstSaveEntered.isCompleted, "first update should have reached persistence")

            val second = launch {
                fixture.repository.updateSettings { settings ->
                    transformsRun += "second"
                    settings.copy(isHapticFeedbackEnabled = false)
                }
            }
            runCurrent()
            // The second update must not read-modify-write while the first is still persisting.
            assertEquals(listOf("first"), transformsRun)

            releaseFirstSave.complete(Unit)
            first.join()
            second.join()
            runCurrent()

            assertEquals(listOf("first", "second"), transformsRun)
            val settings = fixture.repository.settings.value
            assertTrue(settings.autoSwitchHome, "first update lost")
            assertFalse(settings.isHapticFeedbackEnabled, "second update lost")
            // Persisted state must be the merged settings, not a partial snapshot.
            assertEquals(settings, persistence.loadSettings().getOrThrow())
        }
    }

    @Test
    fun `settings edits issued while another write is in flight all land`() {
        val persistence = FakeBulbPersistence()
        persistence.seedSettings(AppSettings(homes = listOf(WizHome(id = "home-1", name = "Home"))))
        val releaseFirstSave = CompletableDeferred<Unit>()
        var firstSaveParked = false
        persistence.beforeSaveSettings = {
            if (!firstSaveParked) {
                firstSaveParked = true
                releaseFirstSave.await()
            }
        }

        runRepositoryTest(persistence = persistence) { fixture ->
            val repository = fixture.repository
            repository.loadPersistedBulbs()
            runCurrent()

            // The three writes a single ManageBulbs home edit fires (rename + BSSID + SSID), each
            // from its own coroutine the way HomeRoomController issues them.
            val edits = listOf(
                launch {
                    repository.updateSettings { settings ->
                        settings.copy(homes = settings.homes.map { if (it.id == "home-1") it.copy(name = "Renamed") else it })
                    }
                },
                launch {
                    repository.updateSettings { settings ->
                        settings.copy(homes = settings.homes.map { if (it.id == "home-1") it.copy(bssid = "AA:BB:CC:DD:EE:FF") else it })
                    }
                },
                launch {
                    repository.updateSettings { settings ->
                        settings.copy(homes = settings.homes.map { if (it.id == "home-1") it.copy(ssid = "Casa") else it })
                    }
                },
            )
            runCurrent()
            releaseFirstSave.complete(Unit)
            edits.forEach { it.join() }
            runCurrent()

            val home = repository.settings.value.homes.single { it.id == "home-1" }
            assertEquals("Renamed", home.name, "rename lost")
            assertEquals("AA:BB:CC:DD:EE:FF", home.bssid, "bssid lost")
            assertEquals("Casa", home.ssid, "ssid lost")
            // A writer that persisted without the lock would let its parked, partial snapshot
            // land last and wipe the other two edits from storage.
            assertEquals(repository.settings.value, persistence.loadSettings().getOrThrow())
        }
    }

    // ── multi-target scope + Scene capture (ticket #10) ──────────────

    @Test
    fun `toggleTargets fans out and succeeds while any target answers`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()
            protocol.failControlForIp += bulbB.ip

            val result = fixture.repository.toggleTargets(listOf(bulbA.mac, bulbB.mac))
            runCurrent()

            assertTrue(result.isSuccess)
            assertTrue(protocol.turnOnCalls.any { it.first == bulbA.ip })
            assertTrue(protocol.turnOnCalls.any { it.first == bulbB.ip })
            // Every target ran its own optimistic update + rollback: A stays on, B is back off.
            assertEquals(true, fixture.repository.bulbs.value.first { it.mac == bulbA.mac }.state)
            assertEquals(false, fixture.repository.bulbs.value.first { it.mac == bulbB.mac }.state)
        }
    }

    @Test
    fun `toggleTargets fails only when every target failed`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()
            protocol.failControlCalls = true

            val result = fixture.repository.toggleTargets(listOf(bulbA.mac, bulbB.mac))
            runCurrent()

            assertTrue(result.isFailure)
            assertTrue(fixture.repository.bulbs.value.none { it.state }, "every target rolled back")
        }
    }

    @Test
    fun `applyParams turns an off target on before applying the mode temperature`() {
        val protocol = FakeBulbousProtocol()
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, dimming = 10)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulb)
            runCurrent()

            val result = fixture.repository.applyParams(listOf(bulb.mac), LightMode.FOCUS.params)
            runCurrent()

            assertTrue(result.isSuccess)
            // "Turn it on" and "apply the light output" are separate setPilot calls, so an apply
            // on an off target is the turn-on datagram plus the temperature one, at the mode's dimming.
            assertEquals(listOf(bulb.ip to LightMode.FOCUS.dimming), protocol.turnOnCalls)
            assertEquals(listOf(Triple(bulb.ip, LightMode.FOCUS.temp, LightMode.FOCUS.dimming)), protocol.setTemperatureCalls)
        }
    }

    @Test
    fun `applyParams brings every member of a mixed Room up`() {
        val protocol = FakeBulbousProtocol()
        val alreadyOn = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true, dimming = 100)
        val switchedOff = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, dimming = 100)
        protocol.refreshableByMac[alreadyOn.mac] = alreadyOn
        protocol.refreshableByMac[switchedOff.mac] = switchedOff

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(alreadyOn)
            fixture.repository.addBulb(switchedOff)
            runCurrent()
            fixture.repository.createRoom(name = "Cocina", bulbMacs = listOf(alreadyOn.mac, switchedOff.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id
            protocol.turnOnCalls.clear()
            protocol.setTemperatureCalls.clear()

            val result = fixture.repository.applyParams(listOf(roomId), LightMode.RELAX.params)
            runCurrent()

            assertTrue(result.isSuccess)
            // The Room's aggregate state must not stand in for its members': the member that was
            // already on needs its own on-command too, or a mixed Room never comes up together.
            assertTrue(protocol.turnOnCalls.any { it.first == alreadyOn.ip })
            assertTrue(protocol.turnOnCalls.any { it.first == switchedOff.ip })
            assertTrue(protocol.setTemperatureCalls.contains(Triple(alreadyOn.ip, LightMode.RELAX.temp, LightMode.RELAX.dimming)))
            assertTrue(protocol.setTemperatureCalls.contains(Triple(switchedOff.ip, LightMode.RELAX.temp, LightMode.RELAX.dimming)))
        }
    }

    @Test
    fun `captureScene persists the captured scope parameters through the settings seam`() {
        val persistence = FakeBulbPersistence()
        runRepositoryTest(persistence = persistence) { fixture ->
            val scene = CapturedScene(
                id = "scene_1",
                name = "Cocina",
                scopeMacs = listOf("room_kitchen"),
                params = LightMode.RELAX.params
            )

            val result = fixture.repository.captureScene(scene)
            runCurrent()

            assertTrue(result.isSuccess)
            // Read back through persistence, not just the in-memory flow: #13 loads from here.
            assertEquals(listOf(scene), persistence.loadSettings().getOrThrow().scenes)
        }
    }

    // ── Rhythm re-activation (ticket #27) ───────────────────────────────────────────────

    @Test
    fun `reactivateRhythm on a bulb sends the bare state-on and nothing else`() = runRepositoryTest { fixture ->
        val bulb = testBulb(state = false, dimming = 42).copy(schdPsetId = 5)
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.protocol.turnOnCalls.clear()

        val result = fixture.repository.reactivateRhythm(listOf(bulb.mac))
        runCurrent()

        assertTrue(result.isSuccess)
        // The whole command: the bulb resumes its preset only for a write with no mode, brightness
        // or temperature, so any other command list having an entry would mean the preset is
        // suppressed instead of re-activated.
        assertEquals(listOf(bulb.ip), fixture.protocol.reactivateRhythmCalls)
        assertTrue(fixture.protocol.turnOnCalls.isEmpty(), "no dimming-carrying turn-on")
        assertTrue(fixture.protocol.turnOffCalls.isEmpty())
        assertTrue(fixture.protocol.setBrightnessCalls.isEmpty())
        assertTrue(fixture.protocol.setTemperatureCalls.isEmpty())
        assertTrue(fixture.protocol.setColorCalls.isEmpty())
        assertTrue(fixture.protocol.setSceneCalls.isEmpty())
    }

    @Test
    fun `reactivateRhythm turns the bulb on optimistically and rolls back when the write fails`() = runRepositoryTest { fixture ->
        val bulb = testBulb(state = false)
        fixture.repository.addBulb(bulb)
        runCurrent()
        fixture.protocol.failControlCalls = true

        val result = fixture.repository.reactivateRhythm(listOf(bulb.mac))
        runCurrent()

        assertTrue(result.isFailure)
        assertFalse(fixture.repository.bulbs.value.first { it.mac == bulb.mac }.state)
    }

    @Test
    fun `reactivateRhythm on a unanimous Room re-activates every member`() {
        val protocol = FakeBulbousProtocol()
        val bulbA = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true).copy(schdPsetId = 5)
        val bulbB = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = true).copy(schdPsetId = 5)
        protocol.refreshableByMac[bulbA.mac] = bulbA
        protocol.refreshableByMac[bulbB.mac] = bulbB

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulbA)
            fixture.repository.addBulb(bulbB)
            runCurrent()
            fixture.repository.createRoom(name = "Salón", bulbMacs = listOf(bulbA.mac, bulbB.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id

            val result = fixture.repository.reactivateRhythm(listOf(roomId))
            runCurrent()

            assertTrue(result.isSuccess)
            assertEquals(listOf(bulbA.ip, bulbB.ip), protocol.reactivateRhythmCalls.sorted())
            assertTrue(protocol.turnOnCalls.isEmpty(), "no dimming-carrying turn-on")
            assertTrue(protocol.setTemperatureCalls.isEmpty())
            assertTrue(protocol.setSceneCalls.isEmpty())
        }
    }

    @Test
    fun `Room reports the preset only when every member reports the same one`() {
        val protocol = FakeBulbousProtocol()
        val agreeing = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1").copy(schdPsetId = 5)
        val nothingReported = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2")
        protocol.refreshableByMac[agreeing.mac] = agreeing
        protocol.refreshableByMac[nothingReported.mac] = nothingReported

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(agreeing)
            fixture.repository.addBulb(nothingReported)
            runCurrent()

            fixture.repository.createRoom(name = "Salón", bulbMacs = listOf(agreeing.mac, nothingReported.mac))
            runCurrent()
            val mixedRoomId = fixture.repository.settings.value.rooms.first().id
            assertEquals(null, fixture.repository.bulbs.value.first { it.mac == mixedRoomId }.schdPsetId)

            fixture.repository.updateBulb(nothingReported.mac) { it.copy(schdPsetId = 5) }
            runCurrent()
            assertEquals(5, fixture.repository.bulbs.value.first { it.mac == mixedRoomId }.schdPsetId)

            fixture.repository.updateBulb(nothingReported.mac) { it.copy(schdPsetId = 7) }
            runCurrent()
            assertEquals(null, fixture.repository.bulbs.value.first { it.mac == mixedRoomId }.schdPsetId)
        }
    }

    // ── Captured Scenes (#13) ───────────────────────────────────────────

    private fun testScene(
        id: String = "scene_1",
        name: String = "Escena",
        scopeMacs: List<String> = listOf("AAAAAAAAAAAA"),
        params: SceneParams = LightMode.RELAX.params
    ) = CapturedScene(id = id, name = name, scopeMacs = scopeMacs, params = params)

    @Test
    fun `captured scenes survive a restart through the settings seam`() {
        val persistence = FakeBulbPersistence()
        val roomScene = testScene(id = "scene_room", name = "Cocina", scopeMacs = listOf("room_cocina"))
        val bulbScene = testScene(id = "scene_bulb", name = "Escritorio", scopeMacs = listOf("AAAAAAAAAAAA"))

        // First app run: capture both scopes.
        runRepositoryTest(persistence = persistence) { fixture ->
            assertTrue(fixture.repository.captureScene(roomScene).isSuccess)
            assertTrue(fixture.repository.captureScene(bulbScene).isSuccess)
            runCurrent()
        }

        // Second app run over the SAME storage: a fresh repository knows nothing but persistence.
        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            assertEquals(listOf(bulbScene, roomScene), fixture.repository.settings.value.scenes)
        }
    }

    @Test
    fun `captureScene keeps scenes newest first and replaces a re-captured id`() {
        runRepositoryTest { fixture ->
            fixture.repository.captureScene(testScene(id = "scene_1", name = "Primera"))
            fixture.repository.captureScene(testScene(id = "scene_2", name = "Segunda"))
            runCurrent()
            assertEquals(listOf("scene_2", "scene_1"), fixture.repository.settings.value.scenes.map { it.id })

            // Same id (a re-capture) must replace in place, never append a second entry: duplicate
            // ids would also be duplicate LazyColumn keys.
            fixture.repository.captureScene(
                testScene(id = "scene_1", name = "Primera otra vez", params = LightMode.FOCUS.params)
            )
            runCurrent()

            val scenes = fixture.repository.settings.value.scenes
            assertEquals(listOf("scene_1", "scene_2"), scenes.map { it.id })
            assertEquals("Primera otra vez", scenes.first().name)
            assertEquals(LightMode.FOCUS.params, scenes.first().params)
        }
    }

    @Test
    fun `applyScene re-applies a captured bulb Scene through the apply seam`() {
        val protocol = FakeBulbousProtocol()
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = false, dimming = 10)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulb)
            runCurrent()

            val result = fixture.repository.applyScene(testScene(scopeMacs = listOf(bulb.mac)))
            runCurrent()

            assertTrue(result.isSuccess)
            assertEquals(listOf(bulb.ip to LightMode.RELAX.dimming), protocol.turnOnCalls)
            assertEquals(
                listOf(Triple(bulb.ip, LightMode.RELAX.temp, LightMode.RELAX.dimming)),
                protocol.setTemperatureCalls
            )
        }
    }

    @Test
    fun `applyScene fans a captured Room Scene out to the Room's members`() {
        val protocol = FakeBulbousProtocol()
        val first = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true, dimming = 100)
        val second = testBulb(mac = "BBBBBBBBBBBB", ip = "192.168.1.2", state = false, dimming = 100)
        protocol.refreshableByMac[first.mac] = first
        protocol.refreshableByMac[second.mac] = second

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(first)
            fixture.repository.addBulb(second)
            runCurrent()
            fixture.repository.createRoom(name = "Salon", bulbMacs = listOf(first.mac, second.mac))
            runCurrent()
            val roomId = fixture.repository.settings.value.rooms.first().id
            protocol.turnOnCalls.clear()
            protocol.setSceneCalls.clear()

            // A Scene captured from a Room keeps the Room id, so applying it follows the Room's
            // current membership instead of a frozen member list.
            val scene = testScene(
                id = "scene_room",
                scopeMacs = listOf(roomId),
                params = SceneParams(state = true, dimming = 80, temp = null, sceneId = 5)
            )
            val result = fixture.repository.applyScene(scene)
            runCurrent()

            assertTrue(result.isSuccess)
            assertTrue(protocol.turnOnCalls.any { it.first == first.ip })
            assertTrue(protocol.turnOnCalls.any { it.first == second.ip })
            assertTrue(protocol.setSceneCalls.contains(first.ip to 5))
            assertTrue(protocol.setSceneCalls.contains(second.ip to 5))
        }
    }

    @Test
    fun `applyScene turns an off Scene's scope off`() {
        val protocol = FakeBulbousProtocol()
        val bulb = testBulb(mac = "AAAAAAAAAAAA", ip = "192.168.1.1", state = true, dimming = 100)

        runRepositoryTest(protocol = protocol) { fixture ->
            fixture.repository.addBulb(bulb)
            runCurrent()

            val scene = testScene(params = SceneParams(state = false, dimming = 100))
            assertTrue(fixture.repository.applyScene(scene).isSuccess)
            runCurrent()

            assertEquals(listOf(bulb.ip), protocol.turnOffCalls)
            assertTrue(protocol.turnOnCalls.isEmpty())
        }
    }

    @Test
    fun `renameScene renames one Scene and leaves the others alone`() {
        val persistence = FakeBulbPersistence()
        runRepositoryTest(persistence = persistence) { fixture ->
            val first = testScene(id = "scene_1", name = "Uno")
            val second = testScene(id = "scene_2", name = "Dos", params = LightMode.FOCUS.params)
            fixture.repository.captureScene(first)
            fixture.repository.captureScene(second)
            runCurrent()

            assertTrue(fixture.repository.renameScene("scene_1", "Renombrada").isSuccess)
            assertTrue(fixture.repository.renameScene("scene_missing", "Ignorada").isSuccess)
            runCurrent()

            val persisted = persistence.loadSettings().getOrThrow().scenes
            // Newest first, so "Dos" (captured second) leads; the rename only changed the name.
            assertEquals(listOf("Dos", "Renombrada"), persisted.map { it.name })
            // The Scene's scope and params are not touched by a rename.
            assertEquals(first.copy(name = "Renombrada"), persisted.find { it.id == "scene_1" })
            assertEquals(second, persisted.find { it.id == "scene_2" })
        }
    }

    @Test
    fun `deleteScene removes one Scene and persists the rest`() {
        val persistence = FakeBulbPersistence()
        runRepositoryTest(persistence = persistence) { fixture ->
            val kept = testScene(id = "scene_1", name = "Uno")
            fixture.repository.captureScene(kept)
            fixture.repository.captureScene(testScene(id = "scene_2", name = "Dos"))
            runCurrent()

            assertTrue(fixture.repository.deleteScene("scene_2").isSuccess)
            assertTrue(fixture.repository.deleteScene("scene_missing").isSuccess)
            runCurrent()

            assertEquals(listOf(kept), persistence.loadSettings().getOrThrow().scenes)
            assertEquals(listOf(kept), fixture.repository.settings.value.scenes)
        }
    }

    // ── backup restore ───────────────────────────────────────────────

    @Test
    fun `importBackup shows the restored setup without a restart`() {
        val persistence = FakeBulbPersistence()
        val bulb = testBulb(mac = "AABBCCDDEEFF", state = true, dimming = 42, homeId = "home-2")
        persistence.seedBulbs(listOf(bulb))
        persistence.seedSettings(
            AppSettings(
                activeHomeId = "home-2",
                homes = listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa"))
            )
        )
        runRepositoryTest(persistence = persistence) { fixture ->
            val backup = BackupService(persistence).export().getOrThrow()

            // Wipe the store the way a fresh install starts, then restore from the file.
            persistence.clearAllBulbs()
            persistence.seedSettings(AppSettings())
            runCurrent()

            assertTrue(fixture.repository.importBackup(backup).isSuccess)
            runCurrent()

            // Storage AND the in-memory state the UI reads, without a restart.
            assertEquals(listOf(bulb), persistence.loadAllBulbs().getOrThrow())
            assertEquals(listOf(bulb), fixture.repository.bulbs.value)
            assertEquals("home-2", fixture.repository.settings.value.activeHomeId)
            assertEquals(listOf(WizHome.DEFAULT, WizHome(id = "home-2", name = "Casa")), fixture.repository.settings.value.homes)
        }
    }

    @Test
    fun `importBackup refuses a file it cannot read without touching memory or storage`() {
        val persistence = FakeBulbPersistence()
        val bulb = testBulb(mac = "AABBCCDDEEFF")
        persistence.seedBulbs(listOf(bulb))
        runRepositoryTest(persistence = persistence) { fixture ->
            fixture.repository.loadPersistedBulbs()
            runCurrent()

            val result = fixture.repository.importBackup("""{"version":0,"bulbs":[]}""")
            runCurrent()

            assertTrue(result.isFailure)
            assertEquals(listOf("AABBCCDDEEFF"), fixture.repository.bulbs.value.map { it.mac })
            assertEquals(listOf("AABBCCDDEEFF"), persistence.loadAllBulbs().getOrThrow().map { it.mac })
        }
    }

    // ── refresh/discovery merge keeps user-owned fields ──────────────

    /** A bulb whose every user-owned field differs from the defaults a protocol read produces. */
    private fun userOwnedBulb() = testBulb(mac = "AABBCCDDEEFF", ip = "192.168.1.10", isHidden = true)
        .copy(alias = "Cocina", homeId = "home-2", iconType = BulbIconType.DESK, moduleName = "ESP01_SHRGB_03")

    /** Asserts the user-owned fields of [stored] survived the merge into [actual]. */
    private fun assertUserFieldsKept(stored: WizBulb, actual: WizBulb) {
        assertEquals(true, actual.isHidden, "a hidden bulb must stay hidden")
        assertEquals(stored.alias, actual.alias)
        assertEquals(stored.homeId, actual.homeId)
        assertEquals(stored.iconType, actual.iconType)
    }

    @Test
    fun `refreshBulb keeps hidden state and user-owned fields of the stored bulb`() = runRepositoryTest { fixture ->
        val stored = userOwnedBulb()
        fixture.protocol.refreshableByMac[stored.mac] = stored.copy(isOnline = true)
        fixture.repository.addBulb(stored)
        runCurrent()

        // What the bulb answers with: every user-owned field at its default.
        fixture.protocol.refreshableByMac[stored.mac] = WizBulb(
            ip = "192.168.1.99",
            mac = stored.mac,
            state = true,
            dimming = 55,
            moduleName = "ESP01_SHRGB_03"
        )
        val result = fixture.repository.refreshBulb(stored.mac)
        runCurrent()

        assertTrue(result.isSuccess)
        val refreshed = fixture.repository.bulbs.value.first { it.mac == stored.mac }
        assertUserFieldsKept(stored, refreshed)
        // ...while the protocol-owned readings are the fresh ones.
        assertEquals("192.168.1.99", refreshed.ip)
        assertEquals(true, refreshed.state)
        assertEquals(55, refreshed.dimming)
    }

    @Test
    fun `refreshBulb keeps a known capability the read does not report`() = runRepositoryTest { fixture ->
        val stored = userOwnedBulb().copy(hasRgb = true, cctRange = listOf(2200, 2700, 6500))
        fixture.protocol.refreshableByMac[stored.mac] = stored.copy(isOnline = true)
        fixture.repository.addBulb(stored)
        runCurrent()

        fixture.protocol.refreshableByMac[stored.mac] =
            WizBulb(ip = stored.ip, mac = stored.mac, state = true, moduleName = "ESP01_SHRGB_03")
        fixture.repository.refreshBulb(stored.mac)
        runCurrent()

        val refreshed = fixture.repository.bulbs.value.first { it.mac == stored.mac }
        assertEquals(true, refreshed.hasRgb)
        assertEquals(listOf(2200, 2700, 6500), refreshed.cctRange)
    }

    @Test
    fun `discoverBulbs keeps hidden state and user-owned fields of a known bulb`() = runRepositoryTest { fixture ->
        val stored = userOwnedBulb()
        fixture.protocol.refreshableByMac[stored.mac] = stored.copy(isOnline = true)
        fixture.repository.addBulb(stored)
        runCurrent()

        // The same bulb found on the network, user-owned fields back at their defaults.
        fixture.protocol.discoveredBulbs = listOf(
            WizBulb(ip = "192.168.1.77", mac = stored.mac, state = true, dimming = 30, moduleName = "ESP01_SHRGB_03")
        )
        val result = fixture.repository.discoverBulbs()
        runCurrent()

        assertTrue(result.isSuccess)
        val discovered = fixture.repository.bulbs.value.first { it.mac == stored.mac }
        assertUserFieldsKept(stored, discovered)
        assertEquals("192.168.1.77", discovered.ip)
        assertEquals(true, discovered.state)
        assertEquals(30, discovered.dimming)
    }

    @Test
    fun `discoverBulbs keeps hidden state through the capability refresh fan-out`() = runRepositoryTest { fixture ->
        val stored = userOwnedBulb().copy(moduleName = null)
        fixture.protocol.refreshableByMac[stored.mac] = stored.copy(isOnline = true)
        fixture.repository.addBulb(stored)
        runCurrent()
        fixture.protocol.refreshCapabilityRequests.clear()

        // moduleName unknown -> discovery follows up with a capability refresh, which must also
        // not resurrect the hidden bulb.
        fixture.protocol.discoveredBulbs = listOf(WizBulb(ip = "192.168.1.77", mac = stored.mac, state = true))
        fixture.repository.discoverBulbs()
        runCurrent()

        assertTrue(fixture.protocol.refreshCapabilityRequests.any { it.first == stored.mac })
        val discovered = fixture.repository.bulbs.value.first { it.mac == stored.mac }
        assertUserFieldsKept(stored, discovered)
    }
}