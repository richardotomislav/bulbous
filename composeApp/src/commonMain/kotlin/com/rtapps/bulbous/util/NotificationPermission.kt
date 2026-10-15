package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.StateFlow

/**
 * The permission the app's two notices need. Android asks for it at first launch and can be asked
 * again from an Ajustes row; the desktop posts no notices at all (the whole scheduling feature is
 * Android-only, ADR-0002), so [isSupported] is false there and Ajustes hides the row instead of
 * offering a button that could only fail.
 */
interface NotificationPermission {
    /** Whether this platform posts the app's notices. */
    val isSupported: Boolean

    /** Whether notices are allowed right now — a stream, so a row recovers when the user grants. */
    val granted: StateFlow<Boolean>

    /**
     * Asks for the permission: the system dialog while the OS will still show it, and the app's own
     * notification settings once it will not (a permanent denial, or a platform that has no runtime
     * permission to ask for). A no-op where [isSupported] is false.
     */
    fun request()
}

/** The current platform's notice permission — see [NotificationPermission]. */
expect fun notificationPermission(): NotificationPermission
