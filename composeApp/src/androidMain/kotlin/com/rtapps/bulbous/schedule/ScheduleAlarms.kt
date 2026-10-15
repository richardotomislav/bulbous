package com.rtapps.bulbous.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.rtapps.bulbous.repository.AlarmTarget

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

    /**
     * Arms one alarm per target, replacing any alarm the same rule had before.
     *
     * `setAndAllowWhileIdle`, deliberately: it is an *inexact* alarm that still fires under Doze,
     * so lights come on a few minutes late rather than hours late, and the app needs no
     * `SCHEDULE_EXACT_ALARM` — which Android 12+ restricts and 14+ denies by default to anything
     * that is not an alarm clock.
     */
    fun arm(targets: List<AlarmTarget>) {
        val alarmManager = manager ?: return
        targets.forEach { target ->
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                target.at,
                pendingIntent(target.id)
            )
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
