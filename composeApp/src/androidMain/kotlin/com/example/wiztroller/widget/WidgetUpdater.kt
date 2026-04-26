package com.example.wiztroller.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.wiztroller.WizApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Widget auto-refresh mechanism.
 * Listens for bulb state changes and triggers widget updates automatically.
 * 
 * This ensures that all widget instances are updated when:
 * - Bulb state changes (on/off, brightness, etc.)
 * - Bulbs are discovered or removed
 * - Bulb IP addresses change
 */
class WidgetUpdater(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isListening = false

    /**
     * Start listening for bulb state changes and auto-refresh widgets.
     * Call this once when the application starts.
     */
    fun startListening() {
        if (isListening) return
        isListening = true
        
        val repository = WizApplication.instance.repository
        
        scope.launch {
            repository.bulbs.collect { bulbs: List<com.example.wiztroller.model.WizBulb> ->
                // Refresh all widgets whenever bulb state changes
                refreshAllWidgets()
            }
        }
    }

    /**
     * Stop listening for changes.
     * Call this when the application is no longer in the foreground.
     */
    fun stopListening() {
        isListening = false
        scope.cancel()
    }

    /**
     * Manually trigger a refresh of all widget instances.
     */
    suspend fun refreshAllWidgets() {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, WizWidgetReceiver::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        
        if (appWidgetIds.isNotEmpty()) {
            // Notify all widget instances to update their data
            // Using android.R.id.list as the view ID to refresh the entire widget
            AppWidgetManager.getInstance(context).notifyAppWidgetViewDataChanged(
                appWidgetIds,
                android.R.id.list
            )
        }
        
        // Also trigger Glance widget update
        val glanceAppWidgetManager = GlanceAppWidgetManager(context)
        val glanceIds = glanceAppWidgetManager.getGlanceIds(WizWidget::class.java)
        
        glanceIds.forEach { glanceId ->
            WizWidget().update(context, glanceId)
        }
    }

    companion object {
        private var instance: WidgetUpdater? = null
        
        /**
         * Get or create the global WidgetUpdater instance.
         * Call startListening() to begin auto-refreshing.
         */
        fun getInstance(context: Context): WidgetUpdater {
            return instance ?: WidgetUpdater(context.applicationContext).also {
                instance = it
            }
        }
    }
}
