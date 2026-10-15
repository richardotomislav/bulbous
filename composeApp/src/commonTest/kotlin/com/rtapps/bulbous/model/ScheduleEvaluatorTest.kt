package com.rtapps.bulbous.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [evaluateSchedules] with a clock handed in, never read: every expectation below is a decision for a
 * known instant, so day sets, DST, missed runs and expiry are pinned without Android, coroutines or
 * the real time.
 *
 * The zone is a fixed +01:00 ("Madrid in winter") except where a test installs a DST rule. Instants
 * are written with [utc] (millis since the epoch) and the local wall clock a rule names is stated in
 * a comment, so the arithmetic in the test stays visible.
 */
class ScheduleEvaluatorTest {

    @Test
    fun `civil date anchors match the instants these tests are written with`() {
        assertEquals(0L, epochDay(1970, 1, 1))
        assertEquals(20741L, epochDay(2026, 10, 15)) // a Thursday
        assertEquals(20541L, epochDay(2026, 3, 29)) // the last Sunday of March 2026
    }

    @Test
    fun `a Schedule is due on a day in its day set and silent on the others`() {
        // 23:30 local on Thursdays. Wednesday 2026-10-14 23:30 local = 22:30Z.
        val thursdays = schedule(hour = 23, minute = 30, days = setOf(THURSDAY))

        val wednesdayRun = utc(2026, 10, 14, 22, 30)
        val onWednesday = evaluate(
            schedules = listOf(thursdays),
            now = wednesdayRun,
            since = wednesdayRun - 1
        )
        assertEquals(emptyList(), onWednesday.due)
        assertEquals(emptyList(), onWednesday.skipped)

        val thursdayRun = utc(2026, 10, 15, 22, 30)
        val onThursday = evaluate(
            schedules = listOf(thursdays),
            now = thursdayRun,
            since = thursdayRun - 1
        )
        assertEquals(listOf(DueRun("s1", RunSource.SCHEDULE, BULB, OFF, thursdayRun)), onThursday.due)
    }

    @Test
    fun `a run that already happened while the app was awake is neither due nor missed`() {
        // Daily 23:30 local; the app was awake at 23:35 local and is evaluating again at 23:59.
        val seen = utc(2026, 10, 15, 22, 35)
        val result = evaluate(
            schedules = listOf(schedule(hour = 23, minute = 30)),
            now = utc(2026, 10, 15, 22, 59),
            since = seen
        )

        assertEquals(emptyList(), result.due)
        assertEquals(emptyList(), result.skipped)
        // Tomorrow's 23:30 local, i.e. 22:30Z on the 16th.
        assertEquals(listOf(NextRun("s1", utc(2026, 10, 16, 22, 30))), result.nextRuns)
    }

    @Test
    fun `next run lands after a spring-forward gap instead of in it`() {
        // Madrid's 2026 jump: +01:00 until 01:00Z on the 29th, +02:00 after — 02:00 local becomes
        // 03:00 local, so a 02:30 wall clock does not exist that day.
        val zone = LocalZone { millis -> if (millis < utc(2026, 3, 29, 1, 0)) HOUR.toInt() else (2 * HOUR).toInt() }
        val now = utc(2026, 3, 28, 23, 30) // 00:30 local on the 29th

        val result = evaluate(
            schedules = listOf(schedule(hour = 2, minute = 30)),
            now = now,
            since = now,
            zone = zone
        )

        assertEquals(emptyList(), result.due)
        // 01:30Z, which that zone reads as 03:30 local: the first instant after the gap.
        assertEquals(listOf(NextRun("s1", utc(2026, 3, 29, 1, 30))), result.nextRuns)
    }

    @Test
    fun `runs missed since the last seen instant are reported, never caught up`() {
        // Daily 23:30 local. Seen: Monday the 12th at 22:00 local. Now: Thursday the 15th at 22:45.
        val result = evaluate(
            schedules = listOf(schedule(hour = 23, minute = 30)),
            now = utc(2026, 10, 15, 21, 45),
            since = utc(2026, 10, 12, 21, 0)
        )

        assertEquals(emptyList(), result.due)
        assertEquals(3, result.skipped.size)
        assertTrue(result.skipped.all { it.reason == SkipReason.MISSED }, "got ${result.skipped}")
        // Newest first: the 14th, 13th and 12th at 23:30 local (22:30Z each).
        assertEquals(
            listOf(utc(2026, 10, 14, 22, 30), utc(2026, 10, 13, 22, 30), utc(2026, 10, 12, 22, 30)),
            result.skipped.map { it.at }
        )
        assertEquals(
            listOf("s1", "s1", "s1"),
            result.skipped.map { it.id }
        )
    }

    @Test
    fun `a run inside the grace window is applied while an older one is reported missed`() {
        // Both rules were due inside the window (since): one five minutes ago, one half an hour ago.
        val now = utc(2026, 10, 15, 22, 30)
        val result = evaluate(
            schedules = listOf(
                schedule(id = "recent", hour = 23, minute = 25),
                schedule(id = "stale", hour = 23, minute = 0)
            ),
            now = now,
            since = now - HOUR
        )

        assertEquals(listOf("recent"), result.due.map { it.id })
        assertEquals(listOf("stale"), result.skipped.map { it.id })
        assertEquals(SkipReason.MISSED, result.skipped.single().reason)
    }

    @Test
    fun `a target outside the active Home is skipped rather than fired`() {
        val thursdayRun = utc(2026, 10, 15, 22, 30)
        val rule = schedule(hour = 23, minute = 30, days = setOf(THURSDAY))

        val elsewhere = evaluate(
            schedules = listOf(rule),
            now = thursdayRun,
            since = thursdayRun - 1,
            activeHomeId = HOME,
            homeOfTarget = { if (it == BULB) OTHER_HOME else HOME }
        )
        assertEquals(emptyList(), elsewhere.due)
        assertEquals(
            listOf(SkippedRun("s1", RunSource.SCHEDULE, BULB, OFF, thursdayRun, SkipReason.TARGET_OUTSIDE_HOME)),
            elsewhere.skipped
        )

        // The same rule, on the home the target belongs to, fires.
        val atHome = evaluate(
            schedules = listOf(rule),
            now = thursdayRun,
            since = thursdayRun - 1,
            activeHomeId = OTHER_HOME,
            homeOfTarget = { if (it == BULB) OTHER_HOME else HOME }
        )
        assertEquals(listOf("s1"), atHome.due.map { it.id })
    }

    @Test
    fun `a Room target in the active Home is due, and an unknown target is not`() {
        val thursdayRun = utc(2026, 10, 15, 22, 30)
        val result = evaluate(
            schedules = listOf(
                schedule(id = "room", hour = 23, minute = 30, days = setOf(THURSDAY), target = ROOM),
                schedule(id = "gone", hour = 23, minute = 30, days = setOf(THURSDAY), target = "DEADBEEF0000")
            ),
            now = thursdayRun,
            since = thursdayRun - 1,
            homeOfTarget = { if (it == ROOM) HOME else null }
        )

        assertEquals(listOf("room"), result.due.map { it.id })
        assertEquals(listOf("gone"), result.skipped.map { it.id })
        assertEquals(SkipReason.TARGET_OUTSIDE_HOME, result.skipped.single().reason)
    }

    @Test
    fun `a disabled Schedule is never due and never reported`() {
        val thursdayRun = utc(2026, 10, 15, 22, 30)
        val result = evaluate(
            schedules = listOf(
                schedule(enabled = false, hour = 23, minute = 30, days = setOf(THURSDAY))
            ),
            now = thursdayRun,
            since = thursdayRun - 1
        )

        assertEquals(emptyList(), result.due)
        assertEquals(emptyList(), result.skipped)
        assertEquals(emptyList(), result.nextRuns)
    }

    @Test
    fun `a Schedule with no day that can match never runs`() {
        val result = evaluate(
            schedules = listOf(schedule(hour = 23, minute = 30, days = setOf(8, 0))),
            now = utc(2026, 10, 15, 21, 45),
            since = utc(2026, 10, 12, 21, 0)
        )

        assertEquals(emptyList(), result.due)
        assertEquals(emptyList(), result.skipped)
        assertEquals(emptyList(), result.nextRuns)
    }

    @Test
    fun `an expired Timer is expired and never reported as missed`() {
        val now = utc(2026, 10, 15, 21, 0)
        val expired = Timer("expired", fireAt = now - 2 * HOUR, target = BULB, action = OFF)
        val result = evaluate(timers = listOf(expired), now = now, since = now - 3 * HOUR)

        assertEquals(emptyList(), result.due)
        assertEquals(
            listOf(SkippedRun("expired", RunSource.TIMER, BULB, OFF, expired.fireAt, SkipReason.EXPIRED)),
            result.skipped
        )
    }

    @Test
    fun `a Timer inside the grace window fires and a future one waits`() {
        val now = utc(2026, 10, 15, 21, 0)
        val due = Timer("due", fireAt = now - 2 * MINUTE, target = ROOM, action = ActionRef.Mode(LightMode.RELAX))
        val waiting = Timer("waiting", fireAt = now + 5 * MINUTE, target = BULB, action = OFF)

        val result = evaluate(timers = listOf(due, waiting), now = now, since = now - HOUR)

        assertEquals(listOf("due"), result.due.map { it.id })
        assertEquals(RunSource.TIMER, result.due.single().source)
        assertEquals(due.fireAt, result.due.single().at)
        assertEquals(emptyList(), result.skipped)
    }

    @Test
    fun `a Timer whose target left the active Home is skipped, not fired`() {
        val now = utc(2026, 10, 15, 21, 0)
        val timer = Timer("t1", fireAt = now - MINUTE, target = BULB, action = OFF)

        val result = evaluate(
            timers = listOf(timer),
            now = now,
            since = now - HOUR,
            homeOfTarget = { if (it == BULB) OTHER_HOME else HOME }
        )

        assertEquals(emptyList(), result.due)
        assertEquals(SkipReason.TARGET_OUTSIDE_HOME, result.skipped.single().reason)
    }

    @Test
    fun `a rule with no days has no next run while a disabled one carries no expectation`() {
        val result = evaluate(
            schedules = listOf(
                schedule(id = "no-days", hour = 8, minute = 0, days = emptySet()),
                schedule(id = "off", enabled = false, hour = 9, minute = 0)
            ),
            now = utc(2026, 10, 15, 21, 0),
            since = utc(2026, 10, 15, 20, 0)
        )

        assertEquals(emptyList(), result.nextRuns)
        assertNull(result.nextRuns.firstOrNull { it.scheduleId == "off" })
    }

    private fun evaluate(
        schedules: List<Schedule> = emptyList(),
        timers: List<Timer> = emptyList(),
        now: Long,
        since: Long,
        activeHomeId: String = HOME,
        homeOfTarget: (String) -> String? = { HOME },
        zone: LocalZone = winterZone,
        lateFireWindowMillis: Long = DEFAULT_LATE_FIRE_WINDOW_MILLIS
    ) = evaluateSchedules(
        schedules, timers, now, since, activeHomeId, homeOfTarget, zone, lateFireWindowMillis
    )

    private fun schedule(
        id: String = "s1",
        enabled: Boolean = true,
        hour: Int,
        minute: Int,
        days: Set<Int> = EVERY_DAY,
        target: String = BULB,
        action: ActionRef = OFF
    ) = Schedule(id, enabled, target, hour, minute, days, action)

    private companion object {
        const val HOME = "default"
        const val OTHER_HOME = "casa-2"
        const val BULB = "AABBCCDDEEFF"
        const val ROOM = "room_1"
        const val THURSDAY = 4
        val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)
        val OFF = ActionRef.Power(on = false)
        const val HOUR = 3_600_000L
        const val MINUTE = 60_000L

        /** Fixed +01:00 — Madrid in winter. */
        val winterZone = LocalZone { HOUR.toInt() }
    }
}

/** Millis since the epoch for a civil date-time: an instant in UTC, and the wall clock [LocalZone] reads from. */
private fun utc(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
    epochDay(year, month, day) * 86_400_000L + hour * 3_600_000L + minute * 60_000L

/** Days from 1970-01-01 to a proleptic-Gregorian date (Howard Hinnant's `days_from_civil`). */
private fun epochDay(year: Int, month: Int, day: Int): Long {
    val y = if (month <= 2) year - 1 else year
    val era = (if (y >= 0) y else y - 399) / 400
    val dayOfYear = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
    val dayOfEra = (y - era * 400) * 365 + (y - era * 400) / 4 - (y - era * 400) / 100 + dayOfYear
    return era.toLong() * 146_097L + dayOfEra - 719_468L
}
