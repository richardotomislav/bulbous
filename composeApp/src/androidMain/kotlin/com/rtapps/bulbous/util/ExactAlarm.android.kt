package com.rtapps.bulbous.util

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.rtapps.bulbous.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.context.GlobalContext

/**
 * Android's side of [ExactAlarm]: the `AlarmManager` read (through [exactAlarmsAllowed], which the
 * alarm registry also arms with) and the system screen that can change it. Read eagerly in the
 * constructor so the first composition already knows whether the card belongs on screen; [refresh]
 * is what the Programaciones card calls when it resumes.
 */
class AndroidExactAlarm(private val context: Context) : ExactAlarm {

    private val logger = AppLogger("ExactAlarm")
    private val _allowed = MutableStateFlow(exactAlarmsAllowed(context))

    override val allowed: StateFlow<Boolean> = _allowed.asStateFlow()

    override fun refresh() {
        _allowed.value = exactAlarmsAllowed(context)
    }

    /**
     * The ask the card promises: `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` carrying this package, so the
     * system opens this app's own switch instead of a list. Below API 31 the app is allowed exact
     * alarms by default, so the screen does not exist and there is nothing to open; an OEM build that
     * drops it is the only other way here, and that falls back to the bare action (which at worst
     * lands on the list) before giving up loudly rather than pretending the tap did something.
     */
    override fun request() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val activity = MainActivity.instance ?: return
        try {
            activity.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        } catch (e: ActivityNotFoundException) {
            logger.w("request", "no exact-alarm screen for ${context.packageName}: ${e.message}")
            try {
                activity.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            } catch (fallback: ActivityNotFoundException) {
                logger.e("request", "no exact-alarm surface at all", null, fallback)
            }
        }
    }
}

actual fun exactAlarm(): ExactAlarm = GlobalContext.get().get<AndroidExactAlarm>()

/**
 * The platform read behind both the card and the arming choice, in one place so the two can never
 * disagree: exact alarms are governed by `SCHEDULE_EXACT_ALARM` from API 31 (and Android 14 denies
 * it to a fresh install until the user grants it), while below 31 the platform always permits them.
 */
internal fun exactAlarmsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
}
