package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.Timer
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
 * Schedules and Timers at the repository seam (#24): every write goes through the one settings owner
 * (`BulbRepository.updateSettings`) and lands in the same persisted aggregate as the rest of the
 * settings, so a restart brings the rules back — and the rules are only ever data here: what runs is
 * [com.rtapps.bulbous.model.evaluateSchedules]'s decision, tested on its own.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleManagerTest {

    @Test
    fun `Schedules and Timers persist through the settings owner`() = runTest {
        val persistence = FakeBulbPersistence()
        withRepository(persistence) { repository ->
            val onWeekdays = schedule(id = "schedule_1", hour = 23, minute = 30)
            val timer = Timer("timer_1", fireAt = NOW + 30 * MINUTE, target = ROOM, action = OFF)

            assertTrue(repository.upsertSchedule(onWeekdays).isSuccess)
            assertTrue(repository.upsertTimer(timer).isSuccess)
            assertTrue(repository.markSchedulesEvaluated(NOW).isSuccess)

            val stored = persistence.loadSettings().getOrThrow()
            assertEquals(listOf(onWeekdays), stored.schedules)
            assertEquals(listOf(timer), stored.timers)
            assertEquals(NOW, stored.lastSeenAt)
        }
    }

    @Test
    fun `a restart reads the rules back`() = runTest {
        val persistence = FakeBulbPersistence()
        withRepository(persistence) { repository ->
            repository.upsertSchedule(schedule(id = "schedule_1", hour = 7, minute = 5))
            repository.upsertTimer(Timer("timer_1", fireAt = NOW, target = ROOM, action = OFF))
        }

        withRepository(persistence) { restarted ->
            restarted.loadPersistedBulbs()
            assertEquals(listOf("schedule_1"), restarted.settings.value.schedules.map { it.id })
            assertEquals(listOf("timer_1"), restarted.settings.value.timers.map { it.id })
        }
    }

    @Test
    fun `upserting a Schedule replaces it in place and disabling leaves the rest of it alone`() = runTest {
        val persistence = FakeBulbPersistence()
        withRepository(persistence) { repository ->
            repository.upsertSchedule(schedule(id = "schedule_1", hour = 8, minute = 0))
            repository.upsertSchedule(schedule(id = "schedule_2", hour = 9, minute = 0))
            repository.upsertSchedule(schedule(id = "schedule_1", hour = 8, minute = 30))

            assertEquals(listOf("schedule_1", "schedule_2"), repository.settings.value.schedules.map { it.id })
            assertEquals(30, repository.settings.value.schedules.first().minute)

            repository.setScheduleEnabled("schedule_1", enabled = false)

            val disabled = repository.settings.value.schedules.first()
            assertFalse(disabled.enabled)
            assertEquals(30, disabled.minute)
            assertEquals(setOf(WEEKDAY), disabled.days)
        }
    }

    @Test
    fun `deleting removes exactly one rule and unknown ids are a no-op`() = runTest {
        val persistence = FakeBulbPersistence()
        withRepository(persistence) { repository ->
            repository.upsertSchedule(schedule(id = "schedule_1", hour = 8, minute = 0))
            repository.upsertSchedule(schedule(id = "schedule_2", hour = 9, minute = 0))
            repository.upsertTimer(Timer("timer_1", fireAt = NOW, target = ROOM, action = OFF))

            repository.deleteSchedule("schedule_1")
            repository.upsertTimer(Timer("timer_2", fireAt = NOW, target = ROOM, action = OFF))
            repository.deleteTimer("timer_1")
            repository.deleteSchedule("schedule_1")
            repository.deleteTimer("timer_1")

            val stored = persistence.loadSettings().getOrThrow()
            assertEquals(listOf("schedule_2"), stored.schedules.map { it.id })
            assertEquals(listOf("timer_2"), stored.timers.map { it.id })
        }
    }

    private suspend fun TestScope.withRepository(
        persistence: FakeBulbPersistence,
        block: suspend (BulbRepository) -> Unit
    ) {
        // Cancelled in `finally`: the repository's init starts an endless Wi-Fi home-detection loop
        // on this scope, and `runTest` would spin on it at the end of the test otherwise.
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
            block(repository)
        } finally {
            scope.cancel()
        }
    }

    private fun schedule(id: String, hour: Int, minute: Int) = Schedule(
        id = id,
        target = BULB,
        hour = hour,
        minute = minute,
        days = setOf(WEEKDAY),
        action = OFF
    )

    private companion object {
        const val BULB = "AABBCCDDEEFF"
        const val ROOM = "room_1"
        const val WEEKDAY = 5
        const val MINUTE = 60_000L
        const val NOW = 1_762_000_000_000L
        val OFF = ActionRef.Power(on = false)
    }
}
