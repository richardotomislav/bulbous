package com.rtapps.bulbous.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.rtapps.bulbous.repository.AlarmTarget
import com.rtapps.bulbous.util.AlarmArming
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.alarmArming
import com.rtapps.bulbous.util.exactAlarmsAllowed

/**
 * The disposable alarm registry (ADR-0002): one alarm per [AlarmTarget] the persisted rules ask
 * for, rebuilt from those rules on every re-arm. Nothing here is remembered between process starts
 * — an alarm that outlived its rule wakes the app once, the engine finds nothing due, and the next
 * re-arm leaves it out.
 *
 * An alarm is identified by its action string, not by a request code, so two rules can never
 * collide on the same `PendingIntent` and silently lose one of their fires.
 */
class ScheduleAlarms(private val context: Context) {

    private val manager: AlarmManager? = context.getSystemService(AlarmManager::class.java)
    private val logger = AppLogger("ScheduleAlarms")

    /**
     * Arms one alarm per target, replacing any alarm the same rule had before.
     *
     * Exact when the platform allows it (#38), `setAndAllowWhileIdle` when it does not: both fire
     * under Doze, so the difference is timing alone — a run due at 19:18:52 fired at 19:19:05 on the
     * inexact arm, and 8 minutes late in the earlier session. A missing `SCHEDULE_EXACT_ALARM` grant
     * therefore costs the app the precision and never the fire.
     */
    fun arm(targets: List<AlarmTarget>) {
        val alarmManager = manager ?: return
        val arming = alarmArming(exactAlarmsAllowed(context))
        targets.forEach { target ->
            val pending = pendingIntent(target.id)
            when (arming) {
                AlarmArming.EXACT -> try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        target.at,
                        pending
                    )
                } catch (e: SecurityException) {
                    // The grant can be revoked between the read and the call; degrade to the inexact
                    // arm rather than lose the run.
                    logger.w("arm", "exact alarm refused (${e.message}); arming inexact")
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.at, pending)
                }

                AlarmArming.INEXACT ->
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.at, pending)
            }
        }
    }

    private fun pendingIntent(ruleId: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ScheduleAlarmReceiver::class.java)
            .setAction(ACTION_ALARM + ruleId)
            .putExtra(EXTRA_RULE_ID, ruleId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        const val ACTION_ALARM = "com.rtapps.bulbous.SCHEDULE_ALARM/"

        /** The rule the alarm was armed for, carried for the receiver's log line. */
        const val EXTRA_RULE_ID = "rule_id"
    }
}
