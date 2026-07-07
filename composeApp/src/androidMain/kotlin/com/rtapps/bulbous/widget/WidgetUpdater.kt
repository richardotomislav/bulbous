package com.rtapps.bulbous.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.repository.BulbRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Widget auto-refresh mechanism.
 * Listens for bulb state changes and triggers widget updates automatically.
 *
 * This ensures that all widget instances are updated when:
 * - Bulb state changes (on/off, brightness, etc.)
 * - Bulbs are discovered or removed
 * - Bulb IP addresses change
 */
class WidgetUpdater(context: Context) : KoinComponent {
    // Store only the application context to avoid memory leaks
    private val appContext: Context = context.applicationContext
    private var scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isListening = false
    private val repository: BulbRepository by inject()
    private val logger = AppLogger("WidgetUpdater")

    /**
     * True when at least one instance of the Glance widget is placed on a home screen.
     */
    suspend fun hasWidgets(): Boolean =
        GlanceAppWidgetManager(appContext).getGlanceIds(BulbousWidget::class.java).isNotEmpty()

    /**
     * Start listening for bulb state changes and auto-refresh widgets.
     * Called at application start (covers process restart with widgets already placed)
     * and from BulbousWidgetReceiver.onEnabled when the first widget is added.
     * No-ops when no widgets are placed, so the process-wide repository subscription
     * only exists while there is a widget to keep fresh.
     */
    fun startListening() {
        if (isListening) return
        isListening = true

        scope.launch {
            if (!hasWidgets()) {
                isListening = false
                // Close the race where a widget was enabled while the check above was in
                // flight: that onEnabled call saw isListening == true and returned early,
                // so re-check once now that the flag is cleared.
                if (hasWidgets()) startListening()
                return@launch
            }
            // Listen to both bulb changes and scanning state changes
            merge(repository.bulbs, repository.isScanning)
                .debounce(500L) // Debounce updates to prevent flooding
                .collect {
                    try {
                        refreshAllWidgets()
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        logger.e("WidgetUpdater", "Failed to refresh widgets", null, e)
                    }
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
        // Recreate scope for next use
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    }

    /**
     * Manually trigger a refresh of all widget instances.
     */
    suspend fun refreshAllWidgets() {
        // Trigger Glance widget update
        val glanceAppWidgetManager = GlanceAppWidgetManager(appContext)
        val glanceIds = glanceAppWidgetManager.getGlanceIds<BulbousWidget>(BulbousWidget::class.java)
        
        glanceIds.forEach { glanceId ->
            BulbousWidget().update(appContext, glanceId)
        }
    }

    companion object {
        @Volatile
        private var instance: WidgetUpdater? = null
        
        /**
         * Get or create the global WidgetUpdater instance.
         * Call startListening() to begin auto-refreshing.
         */
        fun getInstance(context: Context): WidgetUpdater {
            return instance ?: synchronized(this) {
                instance ?: WidgetUpdater(context).also { instance = it }
            }
        }
    }
}



