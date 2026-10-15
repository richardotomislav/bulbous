package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * A recurring app-side rule (GLOSSARY: Programación): applies [action] to [target] at
 * [hour]:[minute] on the weekdays in [days]. ADR-0002: bulbs cannot be *given* a schedule over the
 * local protocol, so a Schedule is a rule the app runs itself and only fires while the Android app
 * is there to run it. A run missed that way is reported, never caught up.
 *
 * [target] is a Bulb MAC or a Room id (see [WizBulb.ROOM_MAC_PREFIX]). A run reaches a bulb only
 * through the network the app is on, so a target outside the active Home is skipped rather than
 * attempted — see [evaluateSchedules], the only place that decides runs.
 *
 * Schema note (ticket #24, 2026-10-15): `schedules`/`timers` were added to [AppSettings]. Additive
 * only — the default empty list keeps pre-existing settings payloads (no such key) decodable, and
 * no existing key was renamed.
 */
@Serializable
data class Schedule(
    val id: String,
    /** Off keeps the rule but never runs it — a holiday week, not a deletion. */
    val enabled: Boolean = true,
    /** Bulb MAC or Room id. Never a resolved MAC list: a Room's membership is read at fire time. */
    val target: String,
    /** Local wall-clock hour (0-23) in the device's own zone. */
    val hour: Int,
    /** Local wall-clock minute (0-59). */
    val minute: Int,
    /**
     * ISO-8601 weekday numbers (Monday = 1 ... Sunday = 7) — the numbering the platform's
     * `java.time.DayOfWeek.value` uses. Values outside 1..7 never match a day, and an empty set
     * never runs.
     */
    val days: Set<Int> = emptySet(),
    /** What the run applies, by reference — resolved through the saved-action path when it fires. */
    val action: ActionRef
) {
    /** Wall-clock time of day, in milliseconds since local midnight. */
    val millisOfDay: Long get() = (hour * 60L + minute) * MILLIS_PER_MINUTE
}

/** The one definition of a minute in milliseconds, for every Schedule/Timer surface. */
internal const val MILLIS_PER_MINUTE = 60_000L
