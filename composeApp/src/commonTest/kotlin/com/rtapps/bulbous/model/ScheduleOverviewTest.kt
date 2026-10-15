package com.rtapps.bulbous.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Programaciones list's projection of an evaluation: flags for a rule that cannot run, a next
 * run for the ones that can, and the missed-run report's own filter. Fixed clock and a fixed
 * +01:00 zone, like `ScheduleEvaluatorTest` — never the real time.
 */
class ScheduleOverviewTest {

    @Test
    fun `Schedule whose Scene is gone is flagged and promises no next run`() {
        val rows = rows(
            settings = settings(
                schedules = listOf(schedule(action = ActionRef.Scene("scene_deleted"))),
                scenes = listOf(CapturedScene("scene_kept", "Cocina", listOf(BULB), SceneParams(true, 50)))
            )
        )

        assertEquals(ScheduleFlag.SCENE_GONE, rows.single().flag)
        assertNull(rows.single().nextRunAt)
    }

    @Test
    fun `Scene that is still stored resolves and keeps its next run`() {
        val scene = CapturedScene("scene_kept", "Cocina", listOf(BULB), SceneParams(true, 50))
        val rows = rows(
            settings = settings(
                schedules = listOf(schedule(action = ActionRef.Scene(scene.id))),
                scenes = listOf(scene)
            )
        )

        assertNull(rows.single().flag)
        assertEquals(NOW + DAY, rows.single().nextRunAt)
    }

    @Test
    fun `Light mode this build dropped is flagged instead of failing silently`() {
        val rows = rows(
            settings = settings(
                schedules = listOf(schedule(action = ActionRef.Mode("MODE_FROM_A_NEWER_BUILD")))
            )
        )

        assertEquals(ScheduleFlag.MODE_GONE, rows.single().flag)
        assertNull(rows.single().nextRunAt)
    }

    @Test
    fun `target that is gone and a target in another Home are flagged differently`() {
        val gone = rows(settings = settings(schedules = listOf(schedule(target = "AABBCCDDEE11"))))
        assertEquals(ScheduleFlag.TARGET_GONE, gone.single().flag)

        val elsewhere = rows(
            settings = settings(schedules = listOf(schedule(target = "AABBCCDDEE22"))),
            bulbs = listOf(bulb(BULB), bulb("AABBCCDDEE22", homeId = OTHER_HOME))
        )
        assertEquals(ScheduleFlag.TARGET_OTHER_HOME, elsewhere.single().flag)
        assertNull(elsewhere.single().nextRunAt)
    }

    @Test
    fun `Room id resolves through the stored Rooms, not the bulb list`() {
        val rows = rows(
            settings = settings(
                schedules = listOf(schedule(target = ROOM)),
                rooms = listOf(Room(id = ROOM, name = "Salon", homeId = HOME))
            )
        )

        assertNull(rows.single().flag)
        assertEquals(NOW + DAY, rows.single().nextRunAt)
    }

    @Test
    fun `disabled Schedule carries no next run and no flag`() {
        val rows = rows(settings = settings(schedules = listOf(schedule(enabled = false))))

        assertNull(rows.single().flag)
        assertNull(rows.single().nextRunAt)
    }

    @Test
    fun `the report names the runs that did not take effect, not a target the phone cannot reach`() {
        val skipped = listOf(
            SkippedRun("s1", RunSource.SCHEDULE, BULB, OFF, NOW - DAY, SkipReason.MISSED),
            SkippedRun("s2", RunSource.SCHEDULE, OTHER_TARGET, OFF, NOW - DAY, SkipReason.TARGET_OUTSIDE_HOME),
            SkippedRun("s3", RunSource.SCHEDULE, BULB, OFF, NOW - DAY, SkipReason.FAILED),
            SkippedRun("t1", RunSource.TIMER, BULB, OFF, NOW - DAY, SkipReason.EXPIRED)
        )

        assertEquals(listOf("s1", "s3"), missedRunsOf(skipped).map { it.id })
    }

    private fun rows(
        settings: AppSettings,
        bulbs: List<WizBulb> = listOf(bulb(BULB))
    ): List<ScheduleRow> = scheduleRows(settings, bulbs, NOW, zone)

    private fun settings(
        schedules: List<Schedule> = emptyList(),
        scenes: List<CapturedScene> = emptyList(),
        rooms: List<Room> = emptyList()
    ) = AppSettings(
        activeHomeId = HOME,
        homes = listOf(WizHome(id = HOME, name = "Casa")),
        rooms = rooms,
        scenes = scenes,
        schedules = schedules,
    )

    private fun schedule(
        id: String = "s1",
        enabled: Boolean = true,
        target: String = BULB,
        action: ActionRef = OFF
    ) = Schedule(id, enabled, target, hour = 21, minute = 0, days = EVERY_DAY, action = action)

    private fun bulb(mac: String, homeId: String = HOME) = WizBulb(ip = "", mac = mac, homeId = homeId)

    private companion object {
        const val HOME = "default"
        const val OTHER_HOME = "casa-2"
        const val BULB = "AABBCCDDEEFF"
        const val OTHER_TARGET = "AABBCCDDEE11"
        const val ROOM = "room_1"
        const val DAY = 86_400_000L
        val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)
        val OFF = ActionRef.Power(on = false)

        /** 2026-10-15 20:00 UTC = 21:00 local in the fixed +01:00 zone below (a Thursday). */
        const val NOW = 1_792_094_400_000L

        val zone = LocalZone { 3_600_000 }
    }
}
