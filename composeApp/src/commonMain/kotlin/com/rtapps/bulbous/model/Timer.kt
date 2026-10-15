package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * A one-shot rule (GLOSSARY: Temporizador): applies [action] to [target] once, at [fireAt], then it
 * is gone. Cancelling a Timer is deleting it — there is no enabled flag to come back to.
 *
 * Persisted beside [Schedule] in [AppSettings.timers] (schema note on [Schedule]) so a crash never
 * leaves the lights on. A Timer whose instant passed while the app was away is expired and never
 * fired late — see [evaluateSchedules], which decides every run.
 */
@Serializable
data class Timer(
    val id: String,
    /** Absolute fire instant, epoch milliseconds in UTC. */
    val fireAt: Long,
    /** Bulb MAC or Room id, like [Schedule.target]. */
    val target: String,
    val action: ActionRef
)
