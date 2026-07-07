package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * BroadcastReceiver for the WiZ home screen widget.
 * Required by Android to instantiate the GlanceAppWidget.
 *
 * Also drives the WidgetUpdater lifecycle: the process-wide repository subscription that
 * keeps widgets fresh only runs while at least one widget instance exists.
 */
class BulbousWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BulbousWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdater.getInstance(context).startListening()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdater.getInstance(context).stopListening()
    }
}



