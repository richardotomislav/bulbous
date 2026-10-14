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
    val isGlassmorphismEnabled: Boolean = true,
    val isHapticFeedbackEnabled: Boolean = true
)



