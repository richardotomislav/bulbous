package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.DEFAULT_LATE_FIRE_WINDOW_MILLIS
import com.rtapps.bulbous.model.DueRun
import com.rtapps.bulbous.model.LocalZone
import com.rtapps.bulbous.model.RunSource
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.ScheduleEvaluation
import com.rtapps.bulbous.model.SkipReason
import com.rtapps.bulbous.model.SkippedRun
import com.rtapps.bulbous.model.evaluateSchedules
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.deviceLocalZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One alarm the engine must have armed: the rule named by [id] (a Schedule's or a Timer's) needs
 * the app awake at [at]. Derived from the persisted rules on demand, never stored — the registry a
 * re-arm rebuilds is the only thing the engine keeps (ADR-0002).
 */
data class AlarmTarget(val id: String, val at: Long)

/**
 * The engine's half of the scheduling seam (#26): what [evaluateSchedules] decided, applied through
 * the repository's own action path, with the clock bookkeeping a caller must not get wrong.
 * Deliberately free of Android: the alarm plumbing and the notifications are a thin adapter over
 * this class, and every decision it takes is testable with the repository's existing fakes. The one
 * instance lives on [BulbRepository.scheduleRunner].
 *
 * The persisted rules are the only source of truth. [run] re-decides every run from them on every
 * tick and [alarmsAt] re-derives the alarms from them, so a rule that was edited, disabled or
 * deleted since the last tick simply stops appearing — an alarm that outlived its rule wakes the
 * app, finds nothing due, and is forgotten.
 */
class ScheduleRunner(
    private val settings: StateFlow<AppSettings>,
    /** The Home a Bulb MAC or a Room id belongs to, or null when no such entity is known. */
    private val homeOfTarget: (target: String) -> String?,
    private val applyParams: suspend (macs: List<String>, params: SceneParams) -> Result<Unit>,
    /** Explicit power. Never a toggle: a run says "off", not "the other one". */
    private val applyPower: suspend (target: String, on: Boolean) -> Result<Unit>,
    private val updateSettings: suspend ((AppSettings) -> AppSettings) -> Result<Unit>
) {
    private val logger = AppLogger("ScheduleRunner")

    /** Serializes ticks: two evaluations racing on [AppSettings.lastSeenAt] would fire a run twice. */
    private val lock = Mutex()

    private val _skipped = MutableStateFlow<List<SkippedRun>>(emptyList())

    /**
     * Every run this process skipped or failed to apply, oldest first. [SkipReason.MISSED] and
     * [SkipReason.FAILED] entries are the ones a report names (the Programaciones list and the
     * notice); the rest — a target outside the active Home, an expired Timer — are recorded as
     * skipped rather than dropped, so a rule that did not run never disappears without a trace.
     */
    val skipped: StateFlow<List<SkippedRun>> = _skipped.asStateFlow()

    /**
     * One tick: decides every run due at [now], applies it, drops the Timers it consumed and moves
     * the last-seen boundary to [now] — all from the persisted rules. Returns the decision, so the
     * caller can act on the runs that did not take effect — the misses it decided, and the fires
     * this call found refused (see the return value) — and re-arm from [ScheduleEvaluation.nextRuns].
     *
     * [lateFireWindowMillis] is the caller's choice, and it is the whole difference between the two
     * situations the engine wakes up in:
     * - an alarm firing — the app is alive and the alarm may be minutes late under Doze, so the
     *   default window applies the run;
     * - a cold start — the app was absent for a gap, so the caller passes 0 and every occurrence
     *   since [AppSettings.lastSeenAt] is reported as missed with nothing fired late (ADR-0002: the
     *   user chose "skip and tell me").
     *
     * Runs are applied before the boundary moves: a process killed in between re-decides the same
     * runs on the next start, which is better than dropping them. It also moves past a run the bulbs
     * refused, so an occurrence is attempted once and reported once — never retried on a later tick.
     *
     * @return the decision, with [ScheduleEvaluation.skipped] carrying every run that was not
     * applied — refused fires included — in one list: the report and the notice both read it there.
     */
    suspend fun run(
        now: Long,
        lateFireWindowMillis: Long = DEFAULT_LATE_FIRE_WINDOW_MILLIS,
        zone: LocalZone = deviceLocalZone
    ): ScheduleEvaluation = lock.withLock {
        val current = settings.value
        val decision = evaluateSchedules(
            schedules = current.schedules,
            timers = current.timers,
            now = now,
            since = current.lastSeenAt,
            activeHomeId = current.activeHomeId,
            homeOfTarget = homeOfTarget,
            zone = zone,
            lateFireWindowMillis = lateFireWindowMillis
        )

        // A send the bulbs refused is a run that happened and did not land (#31: the OS denies a
        // backgrounded app local-network access), so it is recorded with its own reason rather than
        // left as a log line. One attempt, one entry: the boundary below still moves past this
        // occurrence, so no later tick re-decides it and no retry follows.
        val refused = decision.due
            .filter { apply(it, current.scenes) }
            .map { SkippedRun(it.id, it.source, it.target, it.action, it.at, SkipReason.FAILED) }

        // A Timer is consumed the moment its instant arrives, whether it fired, expired or found
        // its target out of the active Home's reach: a one-shot that survived its own time would
        // fire — or be re-skipped — again on the next tick.
        val consumed = decision.skipped.filter { it.source == RunSource.TIMER }.map { it.id } +
            decision.due.filter { it.source == RunSource.TIMER }.map { it.id }

        // One entry per occurrence, oldest first (the contract callers read): an occurrence this
        // process already recorded must not be appended again when a later tick re-decides it
        // (the boundary write is not instantaneous, so a tick can overlap the previous window).
        val recorded = decision.skipped + refused
        if (recorded.isNotEmpty()) {
            _skipped.update { existing ->
                (existing + recorded).distinctBy { it.id to it.at }
            }
        }
        updateSettings { it.copy(timers = it.timers.filterNot { timer -> timer.id in consumed }, lastSeenAt = now) }

        decision.copy(skipped = recorded)
    }

    /**
     * The instants the engine needs alarms for, as of [now]: every enabled Schedule's next run and
     * every Timer that has not fired yet. A read-only projection of the same rules [run] decides
     * from — it decides and writes nothing itself.
     */
    fun alarmsAt(now: Long, zone: LocalZone = deviceLocalZone): List<AlarmTarget> {
        val current = settings.value
        val nextRuns = evaluateSchedules(
            schedules = current.schedules,
            timers = emptyList(),
            now = now,
            // Nothing can fall inside an empty window, so this pass produces next-runs only.
            since = now,
            activeHomeId = current.activeHomeId,
            homeOfTarget = homeOfTarget,
            zone = zone
        ).nextRuns

        return nextRuns.map { AlarmTarget(it.scheduleId, it.at) } +
            current.timers.filter { it.fireAt > now }.map { AlarmTarget(it.id, it.fireAt) }
    }

    /**
     * Applies one decided run through the repository's own control path — the same seam the UI uses,
     * so optimistic update, rate limiting and the responsive poll apply unchanged.
     *
     * A Power run is an explicit on/off that leaves brightness alone; a Light mode or a captured
     * Scene supplies parameters only (the *run's* target says what is acted on, so a run on a Room
     * reaches the Room, not whatever scope the Scene was captured from). A reference this build can
     * no longer resolve — a deleted Scene, a Light mode it no longer has — is logged and skipped:
     * never a silent no-op, and never a fabricated command.
     *
     * @return true when the target refused the send — the one outcome the caller has to report,
     * because the run fired and the lights did not change. A run that landed, and one with nothing
     * to send, both come back false: neither is a failed fire.
     */
    private suspend fun apply(run: DueRun, scenes: List<CapturedScene>): Boolean {
        val applied = when (val action = run.action) {
            is ActionRef.Power -> applyPower(run.target, action.on)

            is ActionRef.Mode -> {
                val mode = action.mode
                if (mode == null) skipUnresolvable(run) else applyParams(listOf(run.target), mode.params)
            }

            is ActionRef.Scene -> {
                val scene = scenes.firstOrNull { it.id == action.sceneId }
                if (scene == null) skipUnresolvable(run) else applyParams(listOf(run.target), scene.params)
            }
        }
        if (applied.isFailure) {
            logger.w(
                "ScheduleRunner",
                "A fired run did not reach its target",
                context = mapOf(
                    "rule" to run.id,
                    "target" to run.target,
                    "error" to applied.exceptionOrNull()?.message.orEmpty()
                )
            )
        }
        return applied.isFailure
    }

    /**
     * The Programaciones list flags the same reference (see [ActionRef.isResolvable]), so the flag
     * and this skip always name the same rule.
     *
     * Answers success because there was nothing to send: [apply]'s failure means exactly "the bulbs
     * refused a command this run did send", and a reference that no longer resolves is not that.
     */
    private fun skipUnresolvable(run: DueRun): Result<Unit> {
        logger.w(
            "ScheduleRunner",
            "Skipped a run whose action no longer resolves",
            context = mapOf("rule" to run.id, "target" to run.target, "action" to run.action.toString())
        )
        return Result.success(Unit)
    }
}
