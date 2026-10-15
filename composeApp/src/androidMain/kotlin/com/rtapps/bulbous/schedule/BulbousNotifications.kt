package com.rtapps.bulbous.schedule

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.MILLIS_PER_MINUTE
import com.rtapps.bulbous.model.SkipReason
import com.rtapps.bulbous.repository.OFFLINE_NOTICE_DELAY_MILLIS
import java.util.Date

/**
 * The app's two notices, and nothing else (ADR-0002 / story 16-17): a Schedule run that did not take
 * effect — skipped because the app was away, or fired and refused by the bulbs (#31) — and a Bulb
 * that was reachable and stopped answering. One channel carries both, so the user can silence them
 * from one place; both open the app, and both are keyed so a repeat replaces its predecessor
 * instead of stacking.
 *
 * Posting is a no-op without the permission: the missed-run report exists in-app regardless
 * (story 20), so a denied permission loses the reminder, never the fact.
 */
class BulbousNotifications(private val context: Context) {

    private val manager: NotificationManager? = context.getSystemService(NotificationManager::class.java)

    /** Creates the notices channel. Idempotent; called once per process start. */
    fun ensureChannel() {
        val notificationManager = manager ?: return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_notices),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_notices_description)
            }
        )
    }

    /**
     * A Schedule run that did not take effect, and why: it went by while the app was away
     * ([SkipReason.MISSED]) or it fired and the bulbs refused the send ([SkipReason.FAILED], #31).
     * One channel and one id per rule for both, so either replaces its predecessor instead of
     * stacking — the two say different things, never two notices about the same occurrence.
     */
    fun notifyRunNotApplied(ruleId: String, at: Long, target: String, reason: SkipReason) = post(
        id = "missed:$ruleId".hashCode(),
        title = context.getString(
            if (reason == SkipReason.FAILED) R.string.notification_failed_run_title
            else R.string.notification_missed_run_title
        ),
        text = context.getString(
            if (reason == SkipReason.FAILED) R.string.notification_failed_run_body
            else R.string.notification_missed_run_body,
            target,
            timeOfDay(at)
        )
    )

    /** A Bulb that has been unreachable past the threshold — once per outage (story 17). */
    fun notifyBulbOffline(mac: String, label: String) = post(
        id = "offline:$mac".hashCode(),
        title = context.getString(R.string.notification_bulb_offline_title),
        text = context.getString(
            R.string.notification_bulb_offline_body,
            label,
            OFFLINE_NOTICE_DELAY_MILLIS / MILLIS_PER_MINUTE
        )
    )

    private fun post(id: Int, title: String, text: String) {
        val notificationManager = manager ?: return
        if (!notificationManager.areNotificationsEnabled()) return
        notificationManager.notify(
            id,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bulb_outline)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .build()
        )
    }

    /** Tapping a notice opens the app, where the report and the Bulb it names both live. */
    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE
    )

    /** The run's clock time in the user's own format and locale (12/24-hour is their setting). */
    private fun timeOfDay(at: Long): String =
        DateFormat.getTimeFormat(context).format(Date(at))

    private companion object {
        const val CHANNEL_ID = "bulbous_notices"
    }
}
