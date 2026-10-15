package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.RunningEffect
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.network.RateLimiter
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Phone-side effects engine (ticket #12): streams breathing / color-cycling / pulse frames to
 * bulbs over the existing UDP command path. One instance per process, owned by [BulbRepository]
 * and running on its scope — so a running Effect survives in-app navigation (any ViewModel or
 * screen can come and go) and dies with [BulbRepository.close].
 *
 * Frames deliberately bypass the repository's optimistic state: the stored Bulb state stays the
 * base the animation is built around, so stopping the Effect can reconcile the hardware to what
 * the user last chose, and the UI never shows a mid-animation value as if it were a user setting.
 *
 * Cadence stays under the per-bulb [RateLimiter.DEFAULT] budget: every frame goes through the
 * same rate-limited protocol path as a user command, so the engine leaves the limiter headroom
 * for taps, slider drags and post-command refreshes sharing that bucket. A frame rejected by the
 * limiter is dropped, never retried within the tick (a retry storm is exactly what the limiter
 * exists to prevent).
 */
internal class EffectsEngine(
    private val scope: CoroutineScope,
    private val bulbControl: WizBulbControl,
    /** Re-applies the stored state of a scope to the hardware (see [BulbRepository]'s restore). */
    private val restoreScope: suspend (macs: List<String>) -> Result<Unit>
) {
    private val logger = AppLogger("EffectsEngine")

    private val _active = MutableStateFlow<RunningEffect?>(null)

    /** The app-wide Effect currently streaming, or null while idle. */
    val active: StateFlow<RunningEffect?> = _active.asStateFlow()

    private var job: Job? = null

    /**
     * Starts [effect] for [macs] (the scope the user picked: Bulb MACs, Room ids or both), on the
     * physical [targets] the repository already resolved. Switching to a different scope or
     * effect replaces the running one.
     */
    fun start(
        targets: List<WizBulb>,
        macs: List<String>,
        effect: Effect,
        speed: Float = EffectSpeed.DEFAULT
    ): Result<Unit> {
        if (targets.isEmpty()) {
            return Result.failure(WizError.BulbError("No reachable bulbs to run an effect on"))
        }
        val scopeMacs = macs.distinct()
        // Abandoning a scope mid-animation leaves its bulbs at the last frame — reconcile them.
        _active.value?.let { previous -> if (previous.macs != scopeMacs) restore(previous.macs) }
        job?.cancel()
        _active.value = RunningEffect(effect, EffectSpeed.clamp(speed), scopeMacs)
        job = scope.launch { stream(targets, effect) }
        return Result.success(Unit)
    }

    /** The user's stop (or "app exit" via [shutdown]): cancel the stream and put the bulbs back. */
    fun stop() {
        val previous = _active.value ?: return
        job?.cancel()
        job = null
        _active.value = null
        restore(previous.macs)
    }

    /**
     * Process teardown: cancel without the restore commands — on app exit nothing is left to
     * send them, and the bulbs just stay on their last frame.
     */
    fun shutdown() {
        job?.cancel()
        job = null
        _active.value = null
    }

    /** Applies from the next frame on; the wave animations read it every tick. */
    fun setSpeed(speed: Float) {
        _active.update { it?.copy(speed = EffectSpeed.clamp(speed)) }
    }

    private fun restore(macs: List<String>) {
        scope.launch {
            restoreScope(macs).onFailure { error ->
                logger.w("Effects", "Failed to restore scope after effect", mapOf("error" to (error.message ?: "unknown")))
            }
        }
    }

    /**
     * Frame loop. Phase advances by the frame interval, so the animation keeps its timing even
     * when a frame is skipped; a bulb that has not answered the previous frame is skipped
     * instead of queued behind it (an unreachable bulb cannot stall the other targets).
     */
    private suspend fun CoroutineScope.stream(targets: List<WizBulb>, effect: Effect) {
        val inFlight = mutableMapOf<String, Job>()
        var phase = 0f
        while (isActive) {
            val speed = _active.value?.speed ?: EffectSpeed.DEFAULT
            val interval = frameInterval(speed)
            val period = periodFor(effect) / speed.toDouble()
            val framePhase = phase
            targets.forEach { bulb ->
                if (inFlight[bulb.mac]?.isActive == true) return@forEach
                val frame = frameFor(effect, bulb, framePhase)
                inFlight[bulb.mac] = launch { sendFrame(bulb, frame) }
            }
            phase = ((phase + (interval / period).toFloat()) % 1f)
            delay(interval)
        }
    }

    private suspend fun sendFrame(bulb: WizBulb, frame: EffectFrame) {
        val rgb = frame.rgb
        val result = if (rgb != null) {
            bulbControl.setColor(bulb.ip, rgb.first, rgb.second, rgb.third, frame.dimming)
        } else {
            bulbControl.setBrightness(bulb.ip, frame.dimming)
        }
        if (result.isFailure) {
            // Rate-limited or lost: only smoothness is lost, the next tick re-applies.
            logger.d(
                "Effects",
                "Dropped frame",
                mapOf("ip" to bulb.ip, "error" to (result.exceptionOrNull()?.message ?: "unknown"))
            )
        }
    }

    private data class EffectFrame(val dimming: Int, val rgb: Triple<Int, Int, Int>?)

    private fun frameFor(effect: Effect, bulb: WizBulb, phase: Float): EffectFrame = when (effect) {
        Effect.BREATHING -> EffectFrame(scaleToBase(bulb.dimming, 0.5f + 0.5f * cos(TWO_PI * phase)), null)
        Effect.PULSE -> EffectFrame(scaleToBase(bulb.dimming, pulseWave(phase)), null)
        Effect.COLOR_CYCLE -> EffectFrame(bulb.dimming.coerceIn(MIN_DIMMING, MAX_DIMMING), colorCycle(phase))
    }

    /** [weight] 0..1 scales between the dimming floor and the bulb's own base dimming. */
    private fun scaleToBase(base: Int, weight: Float): Int =
        (MIN_DIMMING + (base.coerceIn(MIN_DIMMING, MAX_DIMMING) - MIN_DIMMING) * weight.coerceIn(0f, 1f)).roundToInt()

    /** [weight] 0..1 scales between the dimming floor and the bulb's own base dimming. */
    private fun pulseWave(phase: Float): Float = when {
        phase < PULSE_DIVE -> 1f - phase / PULSE_DIVE
        phase < PULSE_DIVE + PULSE_RECOVER -> (phase - PULSE_DIVE) / PULSE_RECOVER
        else -> 1f
    }

    /** Full-saturation hue sweep; brightness is left to the bulb's stored dimming. */
    private fun colorCycle(phase: Float): Triple<Int, Int, Int> = hsvToRgb(phase * 360f, 1f, 1f)

    private fun hsvToRgb(hue: Float, saturation: Float, value: Float): Triple<Int, Int, Int> {
        val c = value * saturation
        val x = c * (1 - kotlin.math.abs((hue / 60f) % 2 - 1))
        val m = value - c
        val (r, g, b) = when {
            hue < 60 -> Triple(c, x, 0f)
            hue < 120 -> Triple(x, c, 0f)
            hue < 180 -> Triple(0f, c, x)
            hue < 240 -> Triple(0f, x, c)
            hue < 300 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Triple(((r + m) * 255).roundToInt(), ((g + m) * 255).roundToInt(), ((b + m) * 255).roundToInt())
    }

    private fun frameInterval(speed: Float): Duration =
        (BASE_FRAME_INTERVAL / speed.toDouble()).coerceAtLeast(MIN_FRAME_INTERVAL)

    private fun periodFor(effect: Effect): Duration = when (effect) {
        Effect.BREATHING -> BREATHING_PERIOD
        Effect.COLOR_CYCLE -> COLOR_CYCLE_PERIOD
        Effect.PULSE -> PULSE_PERIOD
    }

    private companion object {
        const val TWO_PI = 2f * PI.toFloat()
        const val MIN_DIMMING = 10
        const val MAX_DIMMING = 100

        /** Dive is quick, recovery slower, then a rest at the base dimming. */
        const val PULSE_DIVE = 0.25f
        const val PULSE_RECOVER = 0.45f

        /** Frame cadence at 1x; shorter intervals as speed rises, down to [MIN_FRAME_INTERVAL]. */
        val BASE_FRAME_INTERVAL = 200.milliseconds

        /**
         * Hard floor for the cadence, derived from [RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND]
         * with two requests/s of headroom for the user's own commands and post-command refreshes
         * sharing the same per-bulb bucket.
         */
        val MIN_FRAME_INTERVAL = (1000 / (RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND - 2)).milliseconds

        val BREATHING_PERIOD = 4000.milliseconds
        val PULSE_PERIOD = 2400.milliseconds
        val COLOR_CYCLE_PERIOD = 12000.milliseconds
    }
}
