package com.rtapps.bulbous.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rtapps.bulbous.util.AppLogger
import org.koin.core.context.GlobalContext

/**
 * Re-arms after the two events that wipe the alarm registry: a reboot, and an app update. The
 * process starts for this broadcast, [com.rtapps.bulbous.BulbousApplication] starts the engine,
 * and the engine's rule subscription arms every alarm again from the persisted Schedules and
 * Timers — there is nothing to restore here, because the rules were never the alarms.
 *
 * Deliberately does not tick: a boot is not a cold start the user asked for. A run the phone slept
 * through while it was off is reported the next time the app is opened (ADR-0002: reported, never
 * caught up).
 */
class ScheduleBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AppLogger("ScheduleBootReceiver").i(
            "ScheduleBootReceiver",
            "Re-arming Schedules after ${intent.action}"
        )
        GlobalContext.get().get<ScheduleEngine>().start()
    }
}
