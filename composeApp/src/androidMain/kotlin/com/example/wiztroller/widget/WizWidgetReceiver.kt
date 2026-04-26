package com.example.wiztroller.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * BroadcastReceiver for the WiZ home screen widget.
 * Required by Android to instantiate the GlanceAppWidget.
 */
class WizWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WizWidget()
}
