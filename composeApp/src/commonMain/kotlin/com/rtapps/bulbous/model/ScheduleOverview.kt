package com.rtapps.bulbous.model

/**
 * The Programaciones list's own view of Schedules and their misses, kept pure so both the screen
 * and the tests read the same projection.
 *
 * Nothing here decides a run: [evaluateSchedules] is still the only place that decides, and this
 * file only *projects* one of its evaluations for display. A row's next run is a preview, never a
 * promise — a Schedule that cannot run is flagged and shows no next run at all (ADR-0002: a surface
 * that says "Monday 20:30" for a run that will be skipped is exactly the silent no-op the ADR
 * rejects).
 */

/** Why a listed Schedule will not run as stored. */
enum class ScheduleFlag {
    /** The referenced Scene is no longer in [AppSettings.scenes]. */
    SCENE_GONE,

    /** The action names a Light mode this build no longer has. */
    MODE_GONE,

    /** Neither a Bulb nor a Room in any Home has the target's id any more. */
    TARGET_GONE,

    /**
     * The target exists, but in another Home: a run reaches it only over the network it lives on,
     * so it runs once that Home is the active one.
     */
    TARGET_OTHER_HOME
}

/** One Schedule as the list shows it: [nextRunAt] is null when it will not run for any reason. */
data class ScheduleRow(val schedule: Schedule, val nextRunAt: Long?, val flag: ScheduleFlag?)

/**
 * The Home a Bulb MAC or Room id belongs to, or null when neither carries that id — the resolver
 * [evaluateSchedules] takes, so the list and the evaluator agree on what "outside the active Home"
 * means. [rooms] is consulted first: a virtual Room bulb's mac is the Room id.
 */
fun homeOfTarget(target: String, rooms: List<Room>, bulbs: List<WizBulb>): String? =
    rooms.firstOrNull { it.id == target }?.homeId ?: bulbs.firstOrNull { it.mac == target }?.homeId

/**
 * Why [schedule] will not run, or null when nothing stands in its way. The three action cases are
 * the reference kinds [ActionRef] documents: a stored id whose referent is gone is flagged, never
 * silently skipped.
 */
fun scheduleFlag(schedule: Schedule, settings: AppSettings, bulbs: List<WizBulb>): ScheduleFlag? {
    // The engine's own predicate, so the flag and the skip it explains cannot disagree; the action's
    // type only decides which of the two messages the row shows.
    if (!schedule.action.isResolvable(settings.scenes)) {
        return if (schedule.action is ActionRef.Mode) ScheduleFlag.MODE_GONE else ScheduleFlag.SCENE_GONE
    }
    return when (homeOfTarget(schedule.target, settings.rooms, bulbs)) {
        null -> ScheduleFlag.TARGET_GONE
        settings.activeHomeId -> null
        else -> ScheduleFlag.TARGET_OTHER_HOME
    }
}

/**
 * Every Schedule in the order they are stored, each with its next run preview and its flag.
 *
 * [now] and [zone] must be the caller's own clock reading and zone; the evaluation runs with
 * `since = now` because the row only asks "when next", and the missed runs the engine decided are a
 * separate report (see `BulbRepository.missedScheduleRuns`) that this projection must not invent.
 */
fun scheduleRows(
    settings: AppSettings,
    bulbs: List<WizBulb>,
    now: Long,
    zone: LocalZone
): List<ScheduleRow> {
    val nextRuns = evaluateSchedules(
        schedules = settings.schedules,
        timers = emptyList(),
        now = now,
        since = now,
        activeHomeId = settings.activeHomeId,
        homeOfTarget = { homeOfTarget(it, settings.rooms, bulbs) },
        zone = zone
    ).nextRuns.associate { it.scheduleId to it.at }

    return settings.schedules.map { schedule ->
        val flag = scheduleFlag(schedule, settings, bulbs)
        ScheduleRow(
            schedule = schedule,
            nextRunAt = if (flag == null) nextRuns[schedule.id] else null,
            flag = flag
        )
    }
}

/**
 * The entries a report names: the runs that did not take effect. A miss never ran; a [SkipReason.FAILED]
 * run fired and never reached the bulbs — the user has to hear about both. A target outside the active
 * Home says where the phone is rather than that anything was lost, and an expired Timer is stale state
 * to drop — neither is news for the user (see [SkipReason]).
 */
fun missedRunsOf(skipped: List<SkippedRun>): List<SkippedRun> =
    skipped.filter { it.reason == SkipReason.MISSED || it.reason == SkipReason.FAILED }
