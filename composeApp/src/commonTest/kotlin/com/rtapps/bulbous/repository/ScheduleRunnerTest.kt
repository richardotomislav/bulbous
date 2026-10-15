package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.DEFAULT_LATE_FIRE_WINDOW_MILLIS
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.LocalZone
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.SkipReason
import com.rtapps.bulbous.model.Timer
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.isResolvable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The engine's half of the scheduling seam (#26), driven through [BulbRepository] with the same
 * fakes the rest of the repository tests use: what a decided run does to the hardware (which
 * command the protocol was asked to send), what is skipped, and which alarms the rules ask for.
 *
 * The zone is pinned to UTC here so a wall clock is plain arithmetic; on a device it is the
 * platform's own zone rules (see `util/TimeUtils`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleRunnerTest {

    @Test
    fun `due Light mode run applies the mode through the repository's control path`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Mode(LightMode.RELAX))
        withRepository(schedules = listOf(schedule)) { repository, protocol ->
            val decision = repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(1, decision.due.size)
            assertEquals(listOf(BULB_IP to 30), protocol.turnOnCalls)
            assertEquals(listOf(Triple(BULB_IP, 2400, 30)), protocol.setTemperatureCalls)
        }
    }

    @Test
    fun `due Scene run applies the stored Scene to the run's own target`() = runTest {
        val scene = CapturedScene(
            id = "scene_1",
            name = "Lectura",
            scopeMacs = listOf(OTHER_BULB),
            params = SceneParams(state = true, dimming = 60, temp = 3000)
        )
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Scene("scene_1"))
        withRepository(schedules = listOf(schedule), scenes = listOf(scene)) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            // The Scene supplies its look, the run supplies what it acts on: only the run's target
            // is commanded, never whatever scope the Scene was captured from.
            assertEquals(listOf(Triple(BULB_IP, 3000, 60)), protocol.setTemperatureCalls)
            assertEquals(listOf(BULB_IP to 60), protocol.turnOnCalls)
        }
    }

    @Test
    fun `Power run switches off without touching brightness or colour`() = runTest {
        withRepository(
            schedules = listOf(scheduleAt(NOW - MINUTE, action = ActionRef.Power(false)))
        ) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(listOf(BULB_IP), protocol.turnOffCalls)
            assertTrue(protocol.turnOnCalls.isEmpty())
            assertTrue(protocol.setBrightnessCalls.isEmpty())
            assertTrue(protocol.setColorCalls.isEmpty())
        }
    }

    @Test
    fun `Power run switches on at the brightness the bulb already had`() = runTest {
        withRepository(
            schedules = listOf(scheduleAt(NOW - MINUTE, action = ActionRef.Power(true)))
        ) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(listOf(BULB_IP to BULB_DIMMING), protocol.turnOnCalls)
            assertTrue(protocol.setBrightnessCalls.isEmpty())
        }
    }

    @Test
    fun `deleted Scene is skipped, never sent as a fabricated command`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Scene("scene_gone"))
        withRepository(schedules = listOf(schedule)) { repository, protocol ->
            val decision = repository.scheduleRunner.run(NOW, zone = UTC)

            // Decided due (the rule's time came) and then not applied (there is nothing to apply):
            // the difference is what keeps a caller from reporting a run that never happened.
            assertEquals(1, decision.due.size)
            assertTrue(protocol.turnOnCalls.isEmpty())
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertTrue(protocol.setSceneCalls.isEmpty())
            assertTrue(protocol.setTemperatureCalls.isEmpty())
        }
    }

    @Test
    fun `Light mode this build no longer has is skipped`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Mode("CANDLELIGHT"))
        withRepository(schedules = listOf(schedule)) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            assertTrue(protocol.turnOnCalls.isEmpty())
            assertTrue(protocol.setTemperatureCalls.isEmpty())
        }
    }

    @Test
    fun `the flag the list shows and the skip the run takes agree`() = runTest {
        val scenes = listOf(
            CapturedScene("scene_1", "Lectura", listOf(BULB), SceneParams(state = true, dimming = 60))
        )

        assertTrue(ActionRef.Power(true).isResolvable(scenes))
        assertTrue(ActionRef.Mode(LightMode.RELAX).isResolvable(scenes))
        assertTrue(ActionRef.Scene("scene_1").isResolvable(scenes))
        assertFalse(ActionRef.Scene("scene_gone").isResolvable(scenes))
        assertFalse(ActionRef.Mode("CANDLELIGHT").isResolvable(scenes))
    }

    @Test
    fun `target outside the active Home is recorded as skipped, not fired`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Power(false))
        withRepository(
            schedules = listOf(schedule),
            bulbs = listOf(bulb(homeId = "other_home")),
            activeHomeId = "default"
        ) { repository, protocol ->
            val decision = repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(SkipReason.TARGET_OUTSIDE_HOME, decision.skipped.single().reason)
            assertTrue(decision.due.isEmpty())
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertEquals(listOf(schedule.id), repository.skippedScheduleRuns.value.map { it.id })
        }
    }

    @Test
    fun `cold start reports the run it slept through and fires nothing late`() = runTest {
        val sleptThrough = scheduleAt(NOW - 2 * HOUR, action = ActionRef.Power(false))
        withRepository(
            schedules = listOf(sleptThrough),
            lastSeenAt = NOW - 3 * HOUR
        ) { repository, protocol ->
            // The caller's half of the window rule: 0 says "the app was absent", so every
            // occurrence since the last evaluation is reported and none is applied (ADR-0002).
            val decision = repository.scheduleRunner.run(NOW, lateFireWindowMillis = 0, zone = UTC)

            assertEquals(SkipReason.MISSED, decision.skipped.single().reason)
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertEquals(listOf(sleptThrough.id), repository.skippedScheduleRuns.value.map { it.id })
            assertEquals(NOW, repository.settings.value.lastSeenAt)
        }
    }

    @Test
    fun `alarm the OS deferred under Doze still applies its run`() = runTest {
        val deferred = scheduleAt(NOW - 5 * MINUTE, action = ActionRef.Power(false))
        withRepository(
            schedules = listOf(deferred),
            lastSeenAt = NOW - 6 * MINUTE
        ) { repository, protocol ->
            val decision = repository.scheduleRunner.run(NOW, DEFAULT_LATE_FIRE_WINDOW_MILLIS, UTC)

            assertEquals(1, decision.due.size)
            assertTrue(decision.skipped.isEmpty())
            assertEquals(listOf(BULB_IP), protocol.turnOffCalls)
        }
    }

    @Test
    fun `the boundary moves so the same run is never reported twice`() = runTest {
        val sleptThrough = scheduleAt(NOW - 2 * HOUR, action = ActionRef.Power(false))
        withRepository(
            schedules = listOf(sleptThrough),
            lastSeenAt = NOW - 3 * HOUR
        ) { repository, _ ->
            repository.scheduleRunner.run(NOW, lateFireWindowMillis = 0, zone = UTC)
            val second = repository.scheduleRunner.run(NOW + MINUTE, lateFireWindowMillis = 0, zone = UTC)

            assertTrue(second.skipped.isEmpty())
            assertEquals(1, repository.skippedScheduleRuns.value.size)
        }
    }

    @Test
    fun `a fire the bulbs refuse is reported once, with its own reason, and never retried`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Power(false))
        withRepository(
            schedules = listOf(schedule),
            bulbs = listOf(bulb().copy(state = true))
        ) { repository, protocol ->
            // The #31 denial: the alarm fired and the app is alive, but the send is refused — the
            // OS denies a backgrounded app local-network access. It must not be a silent no-op.
            protocol.failControlCalls = true

            val decision = repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(listOf(BULB_IP), protocol.turnOffCalls)
            assertTrue(repository.bulbs.value.single().state, "the refused send changed nothing")
            assertEquals(SkipReason.FAILED, decision.skipped.single().reason)
            assertEquals(
                listOf(schedule.id to SkipReason.FAILED),
                repository.skippedScheduleRuns.value.map { it.id to it.reason }
            )

            // The boundary moved past this occurrence inside the same tick, so the next tick neither
            // retries the send nor reports the run again.
            protocol.turnOffCalls.clear()
            val second = repository.scheduleRunner.run(NOW + MINUTE, zone = UTC)

            assertTrue(second.due.isEmpty())
            assertTrue(second.skipped.isEmpty())
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertEquals(1, repository.skippedScheduleRuns.value.size)
        }
    }

    @Test
    fun `due Timer fires and is consumed`() = runTest {
        val timer = Timer("timer_1", fireAt = NOW - MINUTE, target = BULB, action = ActionRef.Power(false))
        withRepository(timers = listOf(timer), lastSeenAt = NOW - 2 * MINUTE) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(listOf(BULB_IP), protocol.turnOffCalls)
            assertTrue(repository.settings.value.timers.isEmpty())

            // One-shot: a second tick must not fire it again.
            protocol.turnOffCalls.clear()
            repository.scheduleRunner.run(NOW + MINUTE, zone = UTC)
            assertTrue(protocol.turnOffCalls.isEmpty())
        }
    }

    @Test
    fun `expired Timer is dropped without being reported as missed`() = runTest {
        val timer = Timer("timer_1", fireAt = NOW - 3 * HOUR, target = BULB, action = ActionRef.Power(false))
        withRepository(timers = listOf(timer), lastSeenAt = NOW - 4 * HOUR) { repository, protocol ->
            val decision = repository.scheduleRunner.run(NOW, lateFireWindowMillis = 0, zone = UTC)

            assertEquals(SkipReason.EXPIRED, decision.skipped.single().reason)
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertTrue(repository.settings.value.timers.isEmpty())
        }
    }

    @Test
    fun `out-of-Home Timer is consumed once and never re-skipped`() = runTest {
        val timer = Timer("timer_1", fireAt = NOW - MINUTE, target = OTHER_BULB, action = ActionRef.Power(false))
        withRepository(
            timers = listOf(timer),
            bulbs = listOf(bulb(), bulb(mac = OTHER_BULB, homeId = "other_home")),
            lastSeenAt = NOW - 2 * MINUTE
        ) { repository, protocol ->
            val first = repository.scheduleRunner.run(NOW, zone = UTC)
            val second = repository.scheduleRunner.run(NOW + MINUTE, zone = UTC)

            assertEquals(SkipReason.TARGET_OUTSIDE_HOME, first.skipped.single().reason)
            // Consumed, not parked: a one-shot out of reach is stale state, so the next tick must
            // neither fire it nor append the same occurrence to the report a second time.
            assertTrue(second.skipped.isEmpty())
            assertTrue(repository.settings.value.timers.isEmpty())
            assertTrue(protocol.turnOffCalls.isEmpty())
            assertEquals(listOf(timer.id to timer.fireAt), repository.skippedScheduleRuns.value.map { it.id to it.at })
        }
    }

    @Test
    fun `alarm is armed for every Schedule's next run and every Timer still to come`() = runTest {
        val later = scheduleAt(NOW + 30 * MINUTE, action = ActionRef.Power(false))
        val disabled = scheduleAt(NOW + 30 * MINUTE, action = ActionRef.Power(false), enabled = false)
        val futureTimer = Timer("timer_future", fireAt = NOW + HOUR, target = BULB, action = ActionRef.Power(false))
        val elapsedTimer = Timer("timer_elapsed", fireAt = NOW - HOUR, target = BULB, action = ActionRef.Power(false))

        withRepository(
            schedules = listOf(later, disabled),
            timers = listOf(futureTimer, elapsedTimer),
            lastSeenAt = NOW
        ) { repository, _ ->
            val targets = repository.scheduleRunner.alarmsAt(NOW, UTC)

            assertEquals(
                listOf(later.id to NOW + 30 * MINUTE, futureTimer.id to NOW + HOUR),
                targets.map { it.id to it.at }
            )
        }
    }

    @Test
    fun `Room target fires for its members`() = runTest {
        val schedule = scheduleAt(NOW - MINUTE, action = ActionRef.Power(false), target = ROOM)
        withRepository(
            schedules = listOf(schedule),
            rooms = listOf(Room(id = ROOM, name = "Salon", bulbMacs = listOf(BULB)))
        ) { repository, protocol ->
            repository.scheduleRunner.run(NOW, zone = UTC)

            assertEquals(listOf(BULB_IP), protocol.turnOffCalls)
        }
    }

    // ── Harness ─────────────────────────────────────────────────────────────────────────────

    /**
     * Builds a repository over the fakes — one online bulb by default — then runs [block]. Cancelled
     * in `finally`: the repository's init starts an endless home-detection loop on this scope, which
     * `runTest` would otherwise drain at the end of the test.
     *
     * [lastSeenAt] defaults to just past the late-fire window before [NOW], so a run at `NOW - 1min`
     * is due and no earlier occurrence of the same weekly rule is inside the window.
     */
    private suspend fun TestScope.withRepository(
        schedules: List<Schedule> = emptyList(),
        timers: List<Timer> = emptyList(),
        scenes: List<CapturedScene> = emptyList(),
        bulbs: List<WizBulb> = listOf(bulb()),
        rooms: List<Room> = emptyList(),
        activeHomeId: String = "default",
        lastSeenAt: Long = NOW - 20 * MINUTE,
        block: suspend (BulbRepository, FakeBulbousProtocol) -> Unit
    ) {
        val persistence = FakeBulbPersistence()
        persistence.seedBulbs(bulbs)
        persistence.seedSettings(
            AppSettings(
                activeHomeId = activeHomeId,
                rooms = rooms,
                scenes = scenes,
                schedules = schedules,
                timers = timers,
                lastSeenAt = lastSeenAt
            )
        )
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val protocol = FakeBulbousProtocol()
            val repository = BulbRepository(
                protocolCore = protocol,
                bulbControl = protocol,
                discovery = protocol,
                persistence = persistence,
                repositoryScope = scope
            )
            runCurrent()
            repository.loadPersistedBulbs()
            runCurrent()
            block(repository, protocol)
        } finally {
            scope.cancel()
        }
    }

    private fun bulb(mac: String = BULB, homeId: String = "default") =
        WizBulb(ip = BULB_IP, mac = mac, dimming = BULB_DIMMING, homeId = homeId, isOnline = true)

    /**
     * A Schedule that runs once, at the wall clock of [at] on that day — so the evaluator finds
     * exactly one occurrence inside `(lastSeenAt, now]` whenever `lastSeenAt < at <= now`.
     */
    private fun scheduleAt(
        at: Long,
        action: ActionRef,
        target: String = BULB,
        enabled: Boolean = true
    ): Schedule {
        val (hour, minute) = wallClock(at)
        return Schedule(
            id = "schedule_1",
            enabled = enabled,
            target = target,
            hour = hour,
            minute = minute,
            days = setOf(isoDayOfWeek(at)),
            action = action
        )
    }

    /** Hour and minute of [instant] on the pinned UTC clock. */
    private fun wallClock(instant: Long): Pair<Int, Int> {
        val minutesOfDay = instant.mod(MILLIS_PER_DAY) / MINUTE
        return (minutesOfDay / 60).toInt() to (minutesOfDay % 60).toInt()
    }

    /** ISO-8601 weekday of [instant] on the pinned UTC clock; 1970-01-01 was a Thursday. */
    private fun isoDayOfWeek(instant: Long): Int =
        ((instant.floorDiv(MILLIS_PER_DAY) + 3) % 7 + 1).toInt()

    private companion object {
        /** On a whole local minute, so a Schedule's wall clock and its instant line up exactly. */
        const val NOW = 1_762_000_200_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val MILLIS_PER_DAY = 86_400_000L
        const val BULB = "AABBCCDDEEFF"
        const val BULB_IP = "192.168.1.10"
        const val BULB_DIMMING = 42
        const val OTHER_BULB = "112233445566"
        const val ROOM = "room_1"

        /** Pinned zone for every test here: UTC, so the wall clock is the instant's own arithmetic. */
        val UTC = LocalZone { 0 }
    }
}
