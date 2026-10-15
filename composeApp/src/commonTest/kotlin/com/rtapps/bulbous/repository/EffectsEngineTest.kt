package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.network.RateLimiter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Effects engine tests at the repository seam (ticket #12): command rate and lifecycle through
 * the public repository surface, with the fake protocol recording every frame.
 *
 * Virtual time only — the repository scope shares the test scheduler (same fixture discipline as
 * [BulbRepositoryTest]), so a "second" of streaming is a scheduler hop, not a sleep.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EffectsEngineTest {

    private class Fixture(
        val repository: BulbRepository,
        val protocol: FakeBulbousProtocol,
        val scope: CoroutineScope
    )

    private fun TestScope.newFixture(
        bulbs: List<WizBulb> = emptyList(),
        settings: AppSettings = AppSettings()
    ): Fixture {
        val protocol = FakeBulbousProtocol()
        val persistence = FakeBulbPersistence()
        persistence.seedBulbs(bulbs)
        persistence.seedSettings(settings)
        val repositoryScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val repository = BulbRepository(
            protocolCore = protocol,
            bulbControl = protocol,
            discovery = protocol,
            persistence = persistence,
            repositoryScope = repositoryScope
        )
        runCurrent()
        return Fixture(repository, protocol, repositoryScope)
    }

    private fun runEffectTest(
        bulbs: List<WizBulb> = listOf(onlineBulb()),
        settings: AppSettings = AppSettings(),
        block: suspend TestScope.(Fixture) -> Unit
    ) = runTest {
        val fixture = newFixture(bulbs, settings)
        try {
            fixture.repository.loadPersistedBulbs()
            runCurrent()
            block(fixture)
        } finally {
            fixture.scope.cancel()
        }
    }

    private fun onlineBulb(
        mac: String = "AABBCCDDEEFF",
        ip: String = "10.0.0.1",
        dimming: Int = 100,
        state: Boolean = true
    ) = WizBulb(ip = ip, mac = mac, state = state, dimming = dimming, isOnline = true)

    private fun Fixture.dimmings(): List<Int> = protocol.setBrightnessCalls.map { it.second }

    // ── Command rate ─────────────────────────────────────────────────

    @Test
    fun `breathing streams one frame per interval and stays under the bulb rate limit`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)

        advanceTimeBy(1000)
        runCurrent()

        // 200 ms cadence at 1x: frames at t=0, 200 ... 1000.
        assertEquals(6, fixture.protocol.setBrightnessCalls.size)
        assertTrue(fixture.protocol.setBrightnessCalls.size < RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND)
        assertTrue(fixture.protocol.setBrightnessCalls.all { it.first == "10.0.0.1" })
        assertTrue(fixture.dimmings().all { it in 10..100 })
    }

    @Test
    fun `breathing dips to the floor and returns to the stored dimming within one period`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)
        advanceTimeBy(4000)
        runCurrent()

        val dimmings = fixture.dimmings()
        assertTrue(dimmings.isNotEmpty())
        assertEquals(100, dimmings.max()) // back at the bulb's own dimming
        assertTrue(dimmings.min() <= 15) // reached the floor region
        assertTrue(dimmings.first() == 100) // starts from the stored dimming, no jump
    }

    @Test
    fun `speed change applies from the next frame and the cadence stays capped`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)
        advanceTimeBy(1000)
        runCurrent()
        val atNormalSpeed = fixture.protocol.setBrightnessCalls.size

        fixture.repository.setEffectSpeed(2f)
        assertEquals(2f, fixture.repository.activeEffect.value?.speed)
        advanceTimeBy(1000)
        runCurrent()

        // The already-armed 200 ms delay fires first, then 125 ms frames: 7 frames in the second.
        val atDoubleSpeed = fixture.protocol.setBrightnessCalls.size - atNormalSpeed
        assertEquals(7, atDoubleSpeed)
        // 2x would ask for 10 frames/s; the 125 ms floor holds it under the per-bulb budget.
        assertTrue(atDoubleSpeed < RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND)
    }

    @Test
    fun `speed is clamped to the supported range`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.PULSE, speed = 9f).isSuccess)
        assertEquals(EffectSpeed.MAX, fixture.repository.activeEffect.value?.speed)

        fixture.repository.setEffectSpeed(0.1f)
        assertEquals(EffectSpeed.MIN, fixture.repository.activeEffect.value?.speed)
    }

    @Test
    fun `dropped frames are not retried inside the tick`() = runEffectTest { fixture ->
        fixture.protocol.failControlCalls = true
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.PULSE).isSuccess)

        advanceTimeBy(1000)
        runCurrent()

        // One attempt per tick, exactly like the healthy path: a rejected frame is dropped.
        assertEquals(6, fixture.protocol.setBrightnessCalls.size)
        assertNotNull(fixture.repository.activeEffect.value)
    }

    @Test
    fun `color cycling streams rgb frames and leaves the dimming at the stored value`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.COLOR_CYCLE).isSuccess)
        advanceTimeBy(1000)
        runCurrent()

        val frames = fixture.protocol.setColorCalls
        assertEquals(6, frames.size)
        assertTrue(frames.all { it[3] == 100 }) // dimming untouched
        assertTrue(frames.all { frame -> frame.take(3).all { it in 0..255 } })
        assertTrue(frames.map { it[0] }.distinct().size > 1 || frames.map { it[1] }.distinct().size > 1)
    }

    // ── Lifecycle ────────────────────────────────────────────────────

    @Test
    fun `switching the effect keeps the same scope streaming without a stop`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)
        advanceTimeBy(400)
        runCurrent()
        val beforeSwitch = fixture.protocol.setBrightnessCalls.size

        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.PULSE).isSuccess)
        advanceTimeBy(400)
        runCurrent()

        assertEquals(Effect.PULSE, fixture.repository.activeEffect.value?.effect)
        assertTrue(fixture.protocol.setBrightnessCalls.size > beforeSwitch)
        assertTrue(fixture.protocol.turnOnCalls.isEmpty()) // no reconcile for a same-scope switch
    }

    @Test
    fun `stop cancels the stream and reconciles the scope to the stored state`() = runEffectTest(
        bulbs = listOf(onlineBulb(dimming = 60))
    ) { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)
        advanceTimeBy(600)
        runCurrent()
        val framesBeforeStop = fixture.protocol.setBrightnessCalls.size
        assertTrue(framesBeforeStop > 0)

        fixture.repository.stopEffect()
        runCurrent()

        assertNull(fixture.repository.activeEffect.value)
        assertEquals(listOf("10.0.0.1" to 60), fixture.protocol.turnOnCalls) // bulb's stored dimming, not the last frame

        advanceTimeBy(2000)
        runCurrent()
        assertEquals(framesBeforeStop, fixture.protocol.setBrightnessCalls.size) // silence after stop
    }

    @Test
    fun `stopping one scope restores it before the new scope streams`() = runEffectTest(
        bulbs = listOf(onlineBulb(mac = "AABBCCDDEEFF", ip = "10.0.0.1"), onlineBulb(mac = "112233445566", ip = "10.0.0.2"))
    ) { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING).isSuccess)
        advanceTimeBy(400)
        runCurrent()

        assertTrue(fixture.repository.startEffect(listOf("112233445566"), Effect.BREATHING).isSuccess)
        runCurrent()

        assertEquals(listOf("10.0.0.1" to 100), fixture.protocol.turnOnCalls)
        assertEquals(listOf("112233445566"), fixture.repository.activeEffect.value?.macs)
        assertEquals("10.0.0.2", fixture.protocol.setBrightnessCalls.last().first)
    }

    @Test
    fun `repository close stops the stream`() = runEffectTest { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.PULSE).isSuccess)
        advanceTimeBy(400)
        runCurrent()
        val framesBeforeClose = fixture.protocol.setBrightnessCalls.size
        assertTrue(framesBeforeClose > 0)

        fixture.repository.close()
        runCurrent()

        assertNull(fixture.repository.activeEffect.value)
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(framesBeforeClose, fixture.protocol.setBrightnessCalls.size)
    }

    // ── Scope resolution ─────────────────────────────────────────────

    @Test
    fun `room scope expands to its online members`() = runEffectTest(
        bulbs = listOf(onlineBulb(mac = "AABBCCDDEEFF", ip = "10.0.0.1"), onlineBulb(mac = "112233445566", ip = "10.0.0.2")),
        settings = AppSettings(rooms = listOf(Room(id = "room_1", name = "Salon", bulbMacs = listOf("AABBCCDDEEFF", "112233445566"))))
    ) { fixture ->
        assertTrue(fixture.repository.startEffect(listOf("room_1"), Effect.BREATHING).isSuccess)
        advanceTimeBy(400)
        runCurrent()

        assertEquals(setOf("10.0.0.1", "10.0.0.2"), fixture.protocol.setBrightnessCalls.map { it.first }.toSet())
        assertEquals(listOf("room_1"), fixture.repository.activeEffect.value?.macs)
    }

    @Test
    fun `offline or unknown targets never start an effect`() = runEffectTest(
        bulbs = listOf(onlineBulb().copy(isOnline = false))
    ) { fixture ->
        val offline = fixture.repository.startEffect(listOf("AABBCCDDEEFF"), Effect.BREATHING)
        assertTrue(offline.isFailure)
        assertNull(fixture.repository.activeEffect.value)

        val unknown = fixture.repository.startEffect(listOf("FFFFFFFFFFFF"), Effect.BREATHING)
        assertTrue(unknown.isFailure)
        assertNull(fixture.repository.activeEffect.value)
    }

    @Test
    fun `stop and speed with no running effect are no-ops`() = runEffectTest { fixture ->
        fixture.repository.stopEffect()
        fixture.repository.setEffectSpeed(2f)
        runCurrent()

        assertNull(fixture.repository.activeEffect.value)
        assertTrue(fixture.protocol.setBrightnessCalls.isEmpty())
        assertTrue(fixture.protocol.setColorCalls.isEmpty())
    }
}
