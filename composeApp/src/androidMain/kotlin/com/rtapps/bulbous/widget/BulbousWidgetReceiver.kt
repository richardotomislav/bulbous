package com.rtapps.bulbous.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * BroadcastReceiver for the WiZ home screen widget.
 * Required by Android to instantiate the GlanceAppWidget.
 */
class BulbousWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BulbousWidget()
}



