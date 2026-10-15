package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Desktop posts none of the app's notices (ADR-0002: the scheduling feature is Android-only). */
private object NoNotifications : NotificationPermission {
    override val isSupported: Boolean = false
    override val granted: StateFlow<Boolean> = MutableStateFlow(false)
    override fun request() = Unit
}

actual fun notificationPermission(): NotificationPermission = NoNotifications
