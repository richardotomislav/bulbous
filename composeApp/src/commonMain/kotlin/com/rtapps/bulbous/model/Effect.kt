package com.rtapps.bulbous.model

import androidx.compose.runtime.Immutable

/** GLOSSARY Effect: a phone-driven animation streamed to bulbs over UDP. */
enum class Effect {
    BREATHING,
    COLOR_CYCLE,
    PULSE
}

/**
 * The single app-wide Effect currently streaming, or null when idle. One per phone (there is one
 * engine), even though [macs] names the Bulb/Room/multi-selection scope it was started from.
 */
@Immutable
data class RunningEffect(
    val effect: Effect,
    val speed: Float,
    val macs: List<String>
)

/** Speed multiplier bounds shared by the engine's frame cadence and the Control speed slider. */
object EffectSpeed {
    const val MIN = 0.5f
    const val MAX = 2f
    const val STEP = 0.25f
    const val DEFAULT = 1f

    fun clamp(value: Float): Float = value.coerceIn(MIN, MAX)
}
