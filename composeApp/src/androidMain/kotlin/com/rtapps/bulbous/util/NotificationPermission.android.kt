package com.rtapps.bulbous.util

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.rtapps.bulbous.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.context.GlobalContext

/**
 * Android's side of [NotificationPermission]. The dialog itself belongs to [MainActivity] — a
 * permission request needs an `ActivityResultLauncher` registered before onStart — so this class
 * only decides which of the two requests is the useful one, and keeps the granted state fresh
 * (granting it in the system dialog is not our event to observe).
 */
class AndroidNotificationPermission(private val context: Context) : NotificationPermission {

    private val manager: NotificationManager? = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _granted = MutableStateFlow(allowed())

    override val isSupported: Boolean = true
    override val granted: StateFlow<Boolean> = _granted.asStateFlow()

    /**
     * Whether the first-launch ask still has to happen: there is a runtime permission to grant
     * (Android 13+) and this install has never asked. After that the Ajustes row is the way back.
     */
    fun shouldAskOnFirstLaunch(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked() && !allowed()

    /** Records that the first-launch ask happened, so it never asks twice. */
    fun markAsked() = prefs.edit().putBoolean(KEY_ASKED, true).apply()

    /** Re-reads the state after the system dialog closed. */
    fun refresh() { _granted.value = allowed() }

    override fun request() {
        val activity = MainActivity.instance ?: return
        val permanent = asked() && !allowed() &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permanent) {
            activity.launchNotificationPermissionRequest()
        } else {
            // No dialog left to show (or none on this platform): the app's own notification
            // settings are the only surface that can still turn the notices back on.
            activity.openNotificationSettings()
        }
    }

    private fun allowed(): Boolean = manager?.areNotificationsEnabled() == true
    private fun asked(): Boolean = prefs.getBoolean(KEY_ASKED, false)

    private companion object {
        const val PREFS = "bulbous_notifications"
        const val KEY_ASKED = "permissionAsked"
    }
}

actual fun notificationPermission(): NotificationPermission =
    GlobalContext.get().get<AndroidNotificationPermission>()
