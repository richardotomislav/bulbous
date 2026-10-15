package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * Data class for persisting app-wide settings.
 */
@Serializable
data class AppSettings(
    val darkTheme: Boolean = false,
    val followSystem: Boolean = true,
    val isOnboarded: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val isInOnboarding: Boolean = false,
    val activeHomeId: String = "default",
    val autoSwitchHome: Boolean = false,
    val homes: List<WizHome> = listOf(WizHome.DEFAULT),
    val rooms: List<Room> = emptyList(),
    /**
     * Schema note (ticket #10, 2026-10-14): added `scenes`. Additive only — the default keeps
     * pre-existing settings payloads (no such key) decodable, and no existing key was renamed.
     */
    val scenes: List<CapturedScene> = emptyList(),
    /**
     * Schema note (ticket #24, 2026-10-15): added `schedules`, `timers` and `lastSeenAt` — the
     * app-side Schedules and Timers (ADR-0002) and the instant the app was last awake and
     * evaluating them. Additive only — the defaults keep pre-existing settings payloads (no such
     * keys) decodable, and no existing key was renamed.
     */
    val schedules: List<Schedule> = emptyList(),
    val timers: List<Timer> = emptyList(),
    /**
     * When the app was last awake and evaluating Schedules (epoch milliseconds, 0 = never).
     * [evaluateSchedules] reports the runs missed since this instant and never catches them up.
     */
    val lastSeenAt: Long = 0,
    val isGlassmorphismEnabled: Boolean = true,
    val isHapticFeedbackEnabled: Boolean = true,
    /**
     * Language of the app UI: [LANGUAGE_SYSTEM] follows the device, anything else is a BCP 47
     * language tag ("en", "es"). Deliberately a String rather than an enum — a persisted value
     * naming a language a future build dropped must degrade to the system language instead of
     * failing the whole settings decode (same reasoning as the JSON-null tolerance work).
     */
    val language: String = LANGUAGE_SYSTEM,
    /**
     * Schema note (ticket #28, 2026-10-15): added `bulbLastSeen` — epoch millis at which each bulb
     * (by MAC) last answered, so Bulb details can still say when an offline bulb was reachable.
     * Distinct from the app-level [lastSeenAt] the schedule evaluator uses. Additive only: the
     * default keeps payloads written by older builds decodable, no key renamed.
     */
    val bulbLastSeen: Map<String, Long> = emptyMap()
) {
    /** Language tag to apply, or null to keep following the device locale. */
    val languageTag: String? get() = language.takeIf { it != LANGUAGE_SYSTEM }

    companion object {
        const val LANGUAGE_SYSTEM = "system"
    }
}



