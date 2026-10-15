package com.rtapps.bulbous.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/**
 * A firing alarm. It is not a decision — just the reason to decide now (see
 * `evaluateSchedules`): the engine re-decides from the persisted rules, so an alarm belonging to a
 * rule that was edited or deleted in the meantime fires, finds nothing, and re-arms nothing.
 *
 * `goAsync` because the tick talks to real bulbs: the broadcast must not be declared finished
 * before the commands are on the wire.
 */
class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AppLogger("ScheduleAlarmReceiver").i(
            "ScheduleAlarmReceiver",
            "Alarm fired, deciding now",
            context = mapOf("rule" to intent.getStringExtra(ScheduleAlarms.EXTRA_RULE_ID))
        )

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlobalContext.get().get<ScheduleEngine>().onAlarm()
            } finally {
                pending.finish()
            }
        }
    }
}
