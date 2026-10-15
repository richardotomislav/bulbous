package com.rtapps.bulbous.model

/**
 * The scheduling seam: every decision a Schedule or a Timer needs, taken from a clock reading and
 * nothing else. Pure by construction — no coroutines, no platform types, no Android — so day-of-week
 * matching, DST boundaries, "already fired today" and missed-run detection are decided here and
 * testable with a fake clock, and the Android engine (#26) stays a thin adapter: it wakes up, calls
 * [evaluateSchedules], applies the runs it returns, re-arms its alarms on [ScheduleEvaluation.nextRuns]
 * and reports the misses.
 *
 * Callers own two pieces of bookkeeping around this call:
 * - `since` is the instant the app was last awake and evaluating. Advance it to `now` after every
 *   evaluation (the Android engine persists it in [AppSettings.lastSeenAt]) or the same run is
 *   reported again.
 * - An alarm firing is not a decision: it is just a reason to evaluate now. Runs are only *applied*
 *   when they fall inside the app's own grace window, so a rule whose time went by while the app was
 *   gone is reported and skipped, never caught up hours late (ADR-0002).
 */

/**
 * The device's local zone as the evaluator sees it: the UTC offset in milliseconds in effect at
 * [epochMillis]. Injected because the evaluator is pure — the adapter supplies the platform's own
 * rules, e.g. `ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(it)).totalSeconds * 1000`.
 */
fun interface LocalZone {
    fun offsetMillisAt(epochMillis: Long): Int
}

/** Whether a decided run came from a [Schedule] or a [Timer]. */
enum class RunSource { SCHEDULE, TIMER }

/** Why a run did not happen. */
enum class SkipReason {
    /** Its time went by while the app was not there to run it. Reported; never caught up. */
    MISSED,

    /**
     * Its time came and the app tried, but the send did not land — the OS denies a backgrounded app
     * local-network access, so a run that fires while the app is in the background reaches nothing
     * (#31). Reported like a miss and never retried: the lights did not change, and the user has to
     * be able to tell that apart from a run that was never attempted.
     */
    FAILED,

    /** The target is not in the active Home — which includes a target that no longer exists. */
    TARGET_OUTSIDE_HOME,

    /** A [Timer] whose instant went by before the app could run it. Never reported as missed. */
    EXPIRED
}

/** A run to apply now. */
data class DueRun(
    val id: String,
    val source: RunSource,
    val target: String,
    val action: ActionRef,
    /** The instant the run was due, epoch milliseconds. */
    val at: Long
)

/** A run that did not happen, and why. */
data class SkippedRun(
    val id: String,
    val source: RunSource,
    val target: String,
    val action: ActionRef,
    /** The instant the run was due, epoch milliseconds. */
    val at: Long,
    val reason: SkipReason
)

/** When a Schedule will next run. Only enabled Schedules that have days appear here. */
data class NextRun(val scheduleId: String, val at: Long)

/** What one evaluation decided. Lists keep their input order; a Schedule's runs are newest first. */
data class ScheduleEvaluation(
    /** Runs to apply now, schedules then timers. */
    val due: List<DueRun>,
    /**
     * Runs that were not applied. Everything [evaluateSchedules] decided is here, plus a run whose
     * fire the bulbs refused ([SkipReason.FAILED]), which only the caller that applied it can know.
     */
    val skipped: List<SkippedRun>,
    /** One entry per Schedule that will run again; a Schedule missing here never runs. */
    val nextRuns: List<NextRun>
)

/**
 * How late a run may be and still be applied. Inexact alarms drift by minutes under Doze (ADR-0002
 * accepts that for lights); a run further behind than this was missed while the app was away and is
 * reported instead. Callers may pass a tighter window — the Android engine does on a cold start.
 */
const val DEFAULT_LATE_FIRE_WINDOW_MILLIS = 15 * 60_000L

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * `shortcut:` a missed-run report looks back at most this far, so an app that has been away for
 * months reports the last month of runs rather than unbounded history. Upgrade if a report ever has
 * to be exact after a long absence.
 */
private const val MAX_MISSED_LOOKBACK_DAYS = 31L

/**
 * Decides every run for the clock reading [now].
 *
 * A Schedule produces:
 * - one [DueRun] per occurrence in `(since, now]` that is also within [lateFireWindowMillis] of
 *   `now`, in the active Home;
 * - one [SkippedRun] per occurrence in `(since, now]` that is older than that window ([SkipReason.MISSED])
 *   or whose target is not in the active Home ([SkipReason.TARGET_OUTSIDE_HOME]);
 * - nothing at all for an occurrence at or before `since` — the app was awake for it already.
 *
 * A disabled Schedule decides nothing, and a Timer decides from its own instant alone: due within the
 * window, [SkipReason.EXPIRED] before it (and never missed — a one-shot that went by while the app was
 * away is stale state to drop, not news to report), [SkipReason.TARGET_OUTSIDE_HOME] when the target is
 * out of reach.
 *
 * @param since the instant the app was last awake and evaluating (epoch millis, 0 = never).
 * @param homeOfTarget a Bulb MAC or Room id resolved to its Home id, null when it does not exist.
 * @param zone the device's local zone — the wall clock [Schedule.hour]/[Schedule.minute] mean.
 */
fun evaluateSchedules(
    schedules: List<Schedule>,
    timers: List<Timer>,
    now: Long,
    since: Long,
    activeHomeId: String,
    homeOfTarget: (target: String) -> String?,
    zone: LocalZone,
    lateFireWindowMillis: Long = DEFAULT_LATE_FIRE_WINDOW_MILLIS
): ScheduleEvaluation {
    val due = mutableListOf<DueRun>()
    val skipped = mutableListOf<SkippedRun>()
    val nextRuns = mutableListOf<NextRun>()

    schedules.forEach { schedule ->
        if (!schedule.enabled) return@forEach
        nextRunOf(schedule, now, zone)?.let { nextRuns += NextRun(schedule.id, it) }
        occurrencesIn(schedule, from = since, to = now, zone = zone).forEach { at ->
            when {
                homeOfTarget(schedule.target) != activeHomeId -> skipped += SkippedRun(
                    id = schedule.id, source = RunSource.SCHEDULE, target = schedule.target,
                    action = schedule.action, at = at, reason = SkipReason.TARGET_OUTSIDE_HOME
                )
                at >= now - lateFireWindowMillis -> due += DueRun(
                    id = schedule.id, source = RunSource.SCHEDULE, target = schedule.target,
                    action = schedule.action, at = at
                )
                else -> skipped += SkippedRun(
                    id = schedule.id, source = RunSource.SCHEDULE, target = schedule.target,
                    action = schedule.action, at = at, reason = SkipReason.MISSED
                )
            }
        }
    }

    timers.forEach { timer ->
        if (timer.fireAt > now) return@forEach
        when {
            timer.fireAt < now - lateFireWindowMillis -> skipped += SkippedRun(
                id = timer.id, source = RunSource.TIMER, target = timer.target,
                action = timer.action, at = timer.fireAt, reason = SkipReason.EXPIRED
            )
            homeOfTarget(timer.target) != activeHomeId -> skipped += SkippedRun(
                id = timer.id, source = RunSource.TIMER, target = timer.target,
                action = timer.action, at = timer.fireAt, reason = SkipReason.TARGET_OUTSIDE_HOME
            )
            else -> due += DueRun(
                id = timer.id, source = RunSource.TIMER, target = timer.target,
                action = timer.action, at = timer.fireAt
            )
        }
    }

    return ScheduleEvaluation(due = due, skipped = skipped, nextRuns = nextRuns)
}

/**
 * The instants [schedule] falls on inside `(from, to]`, newest first. The day walk starts a day either
 * side of the window because a DST shift can move a wall-clock time across a local midnight (real
 * zones shift by at most a couple of hours, so one day of margin is always enough); the instant
 * filter, not the day filter, is what decides membership.
 */
private fun occurrencesIn(schedule: Schedule, from: Long, to: Long, zone: LocalZone): List<Long> {
    if (schedule.days.isEmpty() || from >= to) return emptyList()
    val lastDay = localDayOf(to, zone) + 1
    val firstDay = maxOf(localDayOf(from, zone) - 1, localDayOf(to, zone) - MAX_MISSED_LOOKBACK_DAYS)
    val timeOfDay = schedule.millisOfDay
    val out = mutableListOf<Long>()
    for (day in lastDay downTo firstDay) {
        if (isoDayOfWeek(day) !in schedule.days) continue
        val at = instantOfLocal(day * MILLIS_PER_DAY + timeOfDay, zone)
        if (at > from && at <= to) out += at
    }
    return out
}

/**
 * The next instant [schedule] runs strictly after [now], or null when it never does (no days, or a
 * day set no weekday number can match). The walk starts a day before `now` for the same DST reason as
 * [occurrencesIn]; seven days always contain a match when the day set is non-empty.
 */
private fun nextRunOf(schedule: Schedule, now: Long, zone: LocalZone): Long? {
    if (schedule.days.isEmpty()) return null
    val timeOfDay = schedule.millisOfDay
    val firstDay = localDayOf(now, zone) - 1
    for (day in firstDay..firstDay + 8) {
        if (isoDayOfWeek(day) !in schedule.days) continue
        val at = instantOfLocal(day * MILLIS_PER_DAY + timeOfDay, zone)
        if (at > now) return at
    }
    return null
}

/** The local civil day number (days since 1970-01-01 in local time) [instant] falls on. */
private fun localDayOf(instant: Long, zone: LocalZone): Long =
    (instant + zone.offsetMillisAt(instant)).floorDiv(MILLIS_PER_DAY)

/** ISO-8601 weekday (Monday = 1 ... Sunday = 7) of a local civil day; 1970-01-01 was a Thursday. */
private fun isoDayOfWeek(epochDay: Long): Int = ((epochDay + 3) % 7 + 7).toInt() % 7 + 1

/**
 * The instant a local wall-clock millis value names, under [zone].
 *
 * `instant = localMillis - offset(instant)` is implicit, so the offset is looked up twice: once at the
 * wall-clock value itself (never more than one offset away from the answer, and offsets are at most a
 * couple of hours), then again at the instant that guess produced. The second answer is consistent for
 * every offset change a real zone has — a wall-clock time inside a spring-forward gap lands on the
 * shifted instant just after it, and one in a repeated fall-back hour lands on its later occurrence.
 */
private fun instantOfLocal(localMillis: Long, zone: LocalZone): Long {
    val guess = localMillis - zone.offsetMillisAt(localMillis)
    return localMillis - zone.offsetMillisAt(guess)
}
