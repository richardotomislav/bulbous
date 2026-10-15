package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.asLocalControlRestrictionOrNull
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.CommonErrorHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Everything that turns a control intent into protocol traffic for [BulbRepository]: the per-mac
 * operations (power, brightness, temperature, color, scene), the Room fan-out, multi-target
 * fan-out and [applyParams] — extracted beside [EffectsEngine] so the repository keeps state,
 * persistence and delegation instead of carrying the whole control surface too.
 *
 * Takes the repository's bulb list/mutex/settings directly (the [GlobalActionExecutor] /
 * [HomeRoomManager] pattern) so it mutates the SAME source of truth; the two callbacks it cannot
 * own are [updateBulb] (the one "mutate one bulb by mac" primitive) and [refreshBulb] (the
 * post-command responsive poll).
 *
 * Optimistic-update contract (spec story 21): every per-mac operation applies its new state
 * *before* the network call and restores the exact prior snapshot if the call (or a thrown
 * exception) fails — see [withOptimisticUpdate].
 */
class BulbControlOperations(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    /** The repository's public `bulbs` list (physical + virtual Rooms); read for a Room's aggregate. */
    private val entities: () -> List<WizBulb>,
    private val settings: StateFlow<AppSettings>,
    private val mutex: Mutex,
    private val bulbControl: WizBulbControl,
    private val scope: CoroutineScope,
    private val updateBulb: suspend (mac: String, update: (WizBulb) -> WizBulb) -> Result<Unit>,
    private val refreshBulb: suspend (mac: String) -> Result<Unit>
) {
    private val logger = AppLogger("BulbControlOperations")

    suspend fun toggleBulb(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            val roomVirtualBulb = entities().find { it.mac == mac }
                ?: return Result.failure(WizError.BulbError("Room bulb $mac not found"))
            val targetState = !roomVirtualBulb.state
            return applyToRoomOrBulb(mac, "toggle") { memberMac ->
                val memberBulb = bulbs.value.find { it.mac == memberMac }
                    ?: return@applyToRoomOrBulb Result.failure(WizError.BulbError("Bulb $memberMac not found"))
                if (targetState) turnOn(memberMac, memberBulb.dimming) else turnOff(memberMac)
            }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetState = !oldBulb.state

        return withOptimisticUpdate(mac, { it.copy(state = targetState) }) {
            val result = if (oldBulb.state) bulbControl.turnOff(oldBulb.ip) else bulbControl.turnOn(oldBulb.ip, oldBulb.dimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Toggle failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun setBrightness(mac: String, dimming: Int): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set brightness") { memberMac -> setBrightness(memberMac, dimming) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = oldBulb.capability.clampDimming(dimming)

        return withOptimisticUpdate(mac, { it.copy(dimming = targetDimming) }) {
            val result = bulbControl.setBrightness(oldBulb.ip, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Brightness failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun setTemperature(mac: String, temp: Int, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set temperature") { memberMac -> setTemperature(memberMac, temp, dimming) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = oldBulb.capability.clampDimming(dimming ?: oldBulb.dimming)
        val targetTemp = oldBulb.capability.clampTemp(temp)

        return withOptimisticUpdate(mac, { it.copy(temp = targetTemp, dimming = targetDimming) }) {
            val result = bulbControl.setTemperature(oldBulb.ip, targetTemp, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Temperature failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set color") { memberMac -> setColor(memberMac, r, g, b, dimming) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = oldBulb.capability.clampDimming(dimming ?: oldBulb.dimming)

        return withOptimisticUpdate(mac, { it.copy(r = r, g = g, b = b, dimming = targetDimming) }) {
            val result = bulbControl.setColor(oldBulb.ip, r, g, b, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Color failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun setScene(mac: String, sceneId: Int): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set scene") { memberMac -> setScene(memberMac, sceneId) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

        return withOptimisticUpdate(mac, { it.copy(sceneId = sceneId) }) {
            val result = bulbControl.setScene(oldBulb.ip, sceneId)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Scene failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun turnOn(mac: String, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "turn on") { memberMac -> turnOn(memberMac, dimming) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = oldBulb.capability.clampDimming(dimming ?: oldBulb.dimming)

        return withOptimisticUpdate(mac, { it.copy(state = true, dimming = targetDimming) }) {
            val result = bulbControl.turnOn(oldBulb.ip, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Turn on failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    suspend fun turnOff(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "turn off") { memberMac -> turnOff(memberMac) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

        return withOptimisticUpdate(mac, { it.copy(state = false) }) {
            val result = bulbControl.turnOff(oldBulb.ip)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Turn off failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    /**
     * Re-activates the manufacturer Rhythm preset of every MAC in [macs] (the Control screen's
     * scope: one Bulb, one Room, or a multi-selection).
     */
    suspend fun reactivateRhythmTargets(macs: List<String>): Result<Unit> =
        fanOutToTargets(macs, "reactivate rhythm") { reactivateRhythm(it) }

    /**
     * Re-activates a bulb's own manufacturer Rhythm preset — the one scheduling-like behaviour the
     * bulb does by itself.
     *
     * Deliberately NOT the turn-on path: it writes no dimming, temperature, mode or scene, since the
     * bulb only resumes the preset for a write that carries none of them (see
     * [WizBulbControl.reactivateRhythm]). Brightness and temperature stay untouched locally too —
     * the bulb re-reports preset and level on the responsive poll.
     */
    private suspend fun reactivateRhythm(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "reactivate rhythm") { memberMac -> reactivateRhythm(memberMac) }
        }
        val oldBulb = mutex.withLock { bulbs.value.find { it.mac == mac } }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

        return withOptimisticUpdate(mac, { it.copy(state = true) }) {
            val result = bulbControl.reactivateRhythm(oldBulb.ip)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Rhythm re-activation failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    // ── Multi-target control ────────────────────────────────────────────────────────────────
    // A pushed Control screen acts on a scope of one or many MACs (Bulb, Room, multi-selection).
    // The per-mac functions above are already Room-aware, so these wrappers stay thin; each target
    // keeps its own optimistic update + rollback.

    suspend fun toggleTargets(macs: List<String>): Result<Unit> =
        fanOutToTargets(macs, "toggle") { toggleBulb(it) }

    suspend fun setTargetsBrightness(macs: List<String>, dimming: Int): Result<Unit> =
        fanOutToTargets(macs, "set brightness") { setBrightness(it, dimming) }

    suspend fun setTargetsTemperature(macs: List<String>, temp: Int, dimming: Int? = null): Result<Unit> =
        fanOutToTargets(macs, "set temperature") { setTemperature(it, temp, dimming) }

    suspend fun setTargetsColor(macs: List<String>, r: Int, g: Int, b: Int): Result<Unit> =
        fanOutToTargets(macs, "set color") { setColor(it, r, g, b, null) }

    /**
     * Applies [params] to every MAC in [macs]. THE apply seam: light modes (#10) pass a
     * [com.rtapps.bulbous.model.LightMode]'s params, captured Scenes (#13) pass a stored
     * [com.rtapps.bulbous.model.CapturedScene]'s.
     *
     * `state` and the light output are separate `setPilot` concerns, so an "on" apply is a
     * turn-on followed by the params. The turn-on is issued unconditionally rather than only
     * when the target looks off: a Room's members can be mixed, and each member needs its own
     * on-command to come up.
     */
    suspend fun applyParams(macs: List<String>, params: SceneParams): Result<Unit> =
        fanOutToTargets(macs, "apply settings") { mac ->
            if (!params.state) return@fanOutToTargets turnOff(mac)

            val onResult = turnOn(mac, params.dimming)
            if (onResult.isFailure) return@fanOutToTargets onResult

            val r = params.r
            val g = params.g
            val b = params.b
            val temp = params.temp
            when {
                params.sceneId != 0 -> setScene(mac, params.sceneId)
                temp != null -> setTemperature(mac, temp, params.dimming)
                r != null && g != null && b != null -> setColor(mac, r, g, b, params.dimming)
                else -> Result.success(Unit)
            }
        }

    /**
     * Generic Room command fan-out. Resolves Room members ONCE from current settings + bulb state
     * (online, non-hidden physical bulbs only — hidden members are excluded like [BulbRepository]'s
     * aggregation and the platform surfaces, and a member that is itself a Room is a data
     * inconsistency: it's asserted+logged and skipped rather than recursed into, so a Room can
     * never fan out into another Room).
     *
     * [action] is invoked once per member MAC, in parallel (`async`/`awaitAll`), and results are
     * aggregated as: failure (with the first error) only if EVERY member failed; otherwise
     * success — matching the exact "success if any bulb succeeded" semantics the 7 original
     * call sites all shared.
     */
    private suspend fun applyToRoomOrBulb(
        roomMac: String,
        operationName: String,
        action: suspend (memberMac: String) -> Result<Unit>
    ): Result<Unit> = runCatchingCancellable("${operationName}Room") {
        val room = settings.value.rooms.find { it.id == roomMac }
            ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Room $roomMac not found"))

        val members = bulbs.value.filter { it.mac in room.bulbMacs && it.isOnline && !it.isHidden }
        val physicalMembers = members.filter { !it.isRoom }
        if (physicalMembers.size != members.size) {
            logger.w(
                "BulbControlOperations",
                "Room $roomMac contains a nested room member — skipping it, no recursion",
                context = mapOf("room" to roomMac)
            )
        }
        if (physicalMembers.isEmpty()) return@runCatchingCancellable Result.success(Unit)

        val results = coroutineScope {
            physicalMembers.map { bulb ->
                async { action(bulb.mac) }
            }.awaitAll()
        }
        if (results.all { it.isFailure }) {
            Result.failure(WizError.BulbError("All bulbs in room failed to $operationName"))
        } else {
            Result.success(Unit)
        }
    }

    /**
     * Generic optimistic-update-with-rollback helper for the per-mac operations above.
     *
     * Snapshot (read old bulb) and optimistic write happen under a SINGLE mutex acquisition —
     * this closes the TOCTOU window the audit flagged, where a separate "read old" lock and a
     * separate "apply optimistic" lock let another coroutine mutate the bulb in between. On
     * [action] failure (or a thrown, non-cancellation exception), the snapshot is restored under
     * one more single lock acquisition.
     *
     * [action] itself (the network call) is intentionally invoked OUTSIDE any lock — never hold
     * the mutex around network I/O (preserves the 2026-05-03 fix).
     */
    private suspend fun <T> withOptimisticUpdate(
        mac: String,
        transform: (WizBulb) -> WizBulb,
        action: suspend () -> Result<T>
    ): Result<T> {
        val snapshot = mutex.withLock {
            val old = bulbs.value.find { it.mac == mac } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            updateBulb(mac) { transform(old) }
            old
        }

        return try {
            val result = action()
            if (result.isFailure) {
                mutex.withLock { updateBulb(mac) { snapshot } }
                // The values were clamped into the bulb's own range before the call, so a -32602
                // here is not a parameter error: it is the WiZ app's local-control scope refusing
                // the write. Surface it as the permissions failure it is.
                val refusal = result.exceptionOrNull()?.asLocalControlRestrictionOrNull()
                if (refusal != null) Result.failure(refusal) else result
            } else {
                result
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            mutex.withLock { updateBulb(mac) { snapshot } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbControlOperations", "withOptimisticUpdate", e))
        }
    }

    /**
     * Fans [action] out to every MAC in [macs] in parallel and aggregates like the Room fan-out:
     * the scope only fails when EVERY target failed, and then with the first target's own error
     * (each target has already rolled its optimistic state back by itself).
     */
    private suspend fun fanOutToTargets(
        macs: List<String>,
        actionName: String,
        action: suspend (String) -> Result<Unit>
    ): Result<Unit> = runCatchingCancellable("${actionName}Targets") {
        val targets = macs.distinct()
        if (targets.isEmpty()) return@runCatchingCancellable Result.success(Unit)

        val results = coroutineScope { targets.map { async { action(it) } }.awaitAll() }
        if (results.all { it.isFailure }) {
            Result.failure(
                results.firstNotNullOfOrNull { it.exceptionOrNull() }
                    ?: WizError.BulbError("All targets failed to $actionName")
            )
        } else {
            if (results.any { it.isFailure }) {
                logger.w("BulbControlOperations", "Some targets failed to $actionName", context = mapOf("targets" to targets.size.toString()))
            }
            Result.success(Unit)
        }
    }

    // Per-mac debounce: rapid control actions (slider drags) previously stacked dozens of
    // overlapping delayed refreshes; now at most one pending poll exists per bulb.
    private val responsivePollLock = Mutex()
    private val responsivePollJobs = mutableMapOf<String, Job>()

    private fun scheduleResponsivePoll(mac: String) {
        scope.launch {
            responsivePollLock.withLock {
                responsivePollJobs[mac]?.cancel()
                responsivePollJobs[mac] = scope.launch {
                    delay(300)
                    refreshBulb(mac)
                }
            }
        }
    }
}
