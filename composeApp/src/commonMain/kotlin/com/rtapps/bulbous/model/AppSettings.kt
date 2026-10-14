package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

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
    // "rooms" is the pre-Rooms persisted key: still read, never written (see RoomsMigration).
    @JsonNames("rooms")
    val rooms: List<Room> = emptyList(),
    val isGlassmorphismEnabled: Boolean = true,
    val isHapticFeedbackEnabled: Boolean = true
)



