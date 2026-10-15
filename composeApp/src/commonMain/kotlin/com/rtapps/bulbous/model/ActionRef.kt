package com.rtapps.bulbous.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a run applies, as a *reference*: on/off, a Light mode, or a captured Scene id. A reference
 * is resolved through the app's saved-action path when the run fires, so neither a [Schedule] nor a
 * [Timer] ever stores resolved parameters, and editing a Scene changes every run that uses it.
 *
 * A Scene id that no longer exists in [AppSettings.scenes] is a reference the list flags and the
 * run skips. [Mode] stores the mode's name rather than the enum for the same reason: a value
 * naming a mode a future build dropped must degrade to "unknown", not fail the decode of every
 * other setting (same reasoning as [AppSettings.language]).
 */
@Serializable
sealed interface ActionRef {

    /** Switch the target on or off, leaving its brightness and colour as they are. */
    @Serializable
    @SerialName("power")
    data class Power(val on: Boolean) : ActionRef

    /** Apply a Light mode. [modeId] is [LightMode.name]. */
    @Serializable
    @SerialName("mode")
    data class Mode(val modeId: String) : ActionRef {
        constructor(mode: LightMode) : this(mode.name)

        /** The stored mode, or null when this build no longer has it (the run is then skipped). */
        val mode: LightMode? get() = LightMode.entries.firstOrNull { it.name == modeId }
    }

    /** Apply a captured Scene by id — see [CapturedScene]. */
    @Serializable
    @SerialName("scene")
    data class Scene(val sceneId: String) : ActionRef
}

/**
 * Whether this reference still names something [scenes] holds: on/off always does, a Light mode only
 * while this build has it, a Scene only while it is still captured.
 *
 * One predicate, so a list flag and a firing path cannot disagree about what will be skipped: the
 * Programaciones list flags the rows this returns false for, and the Android engine (#26) skips
 * exactly those.
 *
 * Ticket #25/#26 note: both branches define this function; the definitions are identical, so a merge
 * keeps either copy.
 */
fun ActionRef.isResolvable(scenes: List<CapturedScene>): Boolean = when (this) {
    is ActionRef.Power -> true
    is ActionRef.Mode -> mode != null
    is ActionRef.Scene -> scenes.any { it.id == sceneId }
}
