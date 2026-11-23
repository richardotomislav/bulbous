package com.rtapps.bulbous.schedule

import android.content.Context
import com.rtapps.bulbous.model.DEFAULT_LATE_FIRE_WINDOW_MILLIS
import com.rtapps.bulbous.model.displayNameOf
import com.rtapps.bulbous.model.missedRunsOf
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.repository.OfflineWatch
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.currentTimeMillis
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The Android side of Schedules and Timers (#26): a thin adapter that gives the shared seam a way to
 * be woken and a voice. Every decision — what is due, what was missed, what to skip — is
 * [com.rtapps.bulbous.model.evaluateSchedules]'s, applied by `ScheduleRunner` through the
 * repository's own action path; all this class owns is the alarm registry, the two triggers that
 * start a tick (app start, an alarm firing) and the notices.
 *
 * The persisted rules are the source of truth and the alarm registry is disposable: [start] arms
 * from the rules whenever they change, so a schedule edited in Ajustes, a schedule added on a
 * device that just booted and a schedule restored from a backup all re-arm the same way.
 */
class ScheduleEngine(
    context: Context,
    private val repository: BulbRepository,
    /** The active home's bulbs, filtered exactly like every other surface (see the facade). */
    private val facade: BulbActionsFacade,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    private val clock: () -> Long = ::currentTimeMillis
) {
    private val logger = AppLogger("ScheduleEngine")
    private val alarms = ScheduleAlarms(context)
    private val notifications = BulbousNotifications(context)
    private val started = AtomicBoolean(false)

    /** Whether this process has decided anything yet — see [onAppStart]. */
    private val decided = AtomicBoolean(false)

    /**
     * Wires this process up: the notices channel, the alarm registry (now, and again on every change
     * to the rules — the app-start re-arm and the post-boot re-arm are this subscription's first
     * emission), the watch for Bulbs that stop answering and the heartbeat that watch needs.
     * Idempotent, so `Application.onCreate`, the boot receiver and the Ajustes row can all call it.
     */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        notifications.ensureChannel()

        scope.launch {
            guarded("alarm re-arm") {
                repository.settings
                    .map { it.schedules to it.timers }
                    .distinctUntilChanged()
                    .collect { rearm(clock()) }
            }
        }

        scope.launch {
            guarded("offline watch") {
                OfflineWatch(repository.bulbs).notices().collect { bulb ->
                    notifications.notifyBulbOffline(bulb.mac, bulb.displayName)
                }
            }
        }

        scope.launch { guarded("reachability poll") { pollReachability() } }
    }

    /**
     * The user opened the app. In a *fresh* process that means the app was absent for a gap: report
     * every run it slept through and fire none of them late, the cold-start half of the window rule
     * (ADR-0002). In a process that has already decided something the app was here all along — its
     * alarms keep ticking with the drift window — so a run the OS merely deferred must still be
     * applied when the user opens the app two minutes late, exactly as the alarm would have.
     *
     * On the engine's own scope either way, because deciding means talking to bulbs and the UI
     * thread must never wait for that.
     */
    fun onAppStart() {
        val window = if (decided.get()) DEFAULT_LATE_FIRE_WINDOW_MILLIS else 0
        scope.launch { guarded("app-start report") { tick(window) } }
    }

    /**
     * An alarm fired: the app is alive, so a run the OS deferred under Doze is applied after all —
     * that is what the default window is for. Suspends until the tick is done, so the receiver that
     * called it can keep the process alive for exactly that long.
     */
    suspend fun onAlarm() {
        guarded("alarm fire") { tick(lateFireWindowMillis = DEFAULT_LATE_FIRE_WINDOW_MILLIS) }
    }

    /**
     * One decision and its consequences: apply what is due, re-arm, report every run that did not
     * take effect (a miss, or a fire the bulbs refused — #31).
     *
     * The last-seen boundary moves here and nowhere else ([ScheduleRunner.run] writes it as part of
     * deciding), so it always names an instant that was actually evaluated: a run whose time went by
     * while the process was on its way out is reported on the next start instead of being absorbed
     * by a backgrounding that never looked at it.
     */
    private suspend fun tick(lateFireWindowMillis: Long) {
        // The rules (and the bulbs that resolve a run's target) live in the persisted state, and
        // `awaitInitialization` is what says the load finished. Deciding before it would decide
        // from the empty defaults — nothing due, nothing missed — and still move the boundary past
        // the runs the app never looked at.
        repository.awaitInitialization()

        val now = clock()
        val decision = repository.scheduleRunner.run(now, lateFireWindowMillis)
        decided.set(true)
        rearm(now)
        // The runs that did not take effect: the misses this tick decided, and the fires it found
        // refused — one notice each, down the same path (see `missedRunsOf`).
        missedRunsOf(decision.skipped).forEach {
            notifications.notifyRunNotApplied(it.id, it.at, labelOf(it.target), it.reason)
        }
    }

    /**
     * Rebuilds the alarm registry from the persisted rules — the only place alarms are created.
     *
     * `shortcut:` the exact-alarm grant (#38) is read when an alarm is armed, so a grant that arrives
     * while one is already armed takes effect at the next re-arm — a rule change, a fire, a boot or an
     * app start — and one fire can still be late. Upgrade if the Programaciones card has to make the
     * already-armed alarms exact the moment it is tapped.
     */
    private suspend fun rearm(now: Long) {
        alarms.arm(repository.scheduleRunner.alarmsAt(now))
    }

    /**
     * The heartbeat the offline notice needs. Nothing else re-checks a Bulb that was fine a moment
     * ago — refreshes happen on app resume and after a command — so without this a Bulb whose power
     * was cut would keep its last known "online" state and its outage would never be observed.
     *
     * One `getPilot` per visible Bulb per [REACHABILITY_POLL_MILLIS] is the steady state the app's
     * refresh economics already assume; a Bulb that stops answering is what flips it to offline,
     * and the watch above takes it from there.
     *
     * Only a real miss counts (`BulbReachability`): a refresh whose request never reached the wire
     * — Android 17 refuses a background local-network send with `EPERM` — leaves the Bulb's state
     * alone, so this loop cannot manufacture a notice out of the app's own blocked access.
     *
     * `shortcut:` the loop lives with this process and stops when the system freezes or kills it, so
     * an idle app can miss the transition until it runs again. Upgrade to a WorkManager job (or a
     * foreground service) if a notice has to arrive while the app is fully frozen.
     */
    private suspend fun pollReachability() {
        while (true) {
            delay(REACHABILITY_POLL_MILLIS)
            facade.visibleEntitiesNow().physical().forEach { bulb -> repository.refreshBulb(bulb.mac) }
        }
    }

    /** The name a person recognizes for a run's target, or the raw MAC / Room id when there is none. */
    private fun labelOf(target: String): String = repository.bulbs.value.displayNameOf(target)

    /** Nothing on this scope may throw: an unhandled failure here would take the process down. */
    private suspend fun guarded(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.e("ScheduleEngine", "$what failed", null, e)
        }
    }

    private companion object {
        /** How often a visible Bulb's reachability is re-checked — see [pollReachability]. */
        const val REACHABILITY_POLL_MILLIS = 60_000L
    }
}
