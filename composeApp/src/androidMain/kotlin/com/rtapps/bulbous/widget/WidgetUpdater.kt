package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Widget auto-refresh mechanism.
 * Listens for bulb state changes and triggers widget updates automatically.
 *
 * This ensures that all widget instances are updated when:
 * - Bulb state changes (on/off, brightness, reachability, etc.)
 * - Bulbs are discovered or removed, hidden or unhidden
 * - Bulb IP addresses change
 * - The active home or the user's custom order changes
 */
class WidgetUpdater(context: Context) : KoinComponent {
    // Store only the application context to avoid memory leaks
    private val appContext: Context = context.applicationContext
    private var scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    @Volatile
    private var isListening = false
    // The widget renders the facade's visible set, so that is what it listens to: watching
    // `repository.bulbs` alone missed the settings side (active home, hidden flags, custom order,
    // which the app, tile and controls panel all write).
    private val facade: BulbActionsFacade by inject()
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
            when (hasWidgetsOrNull()) {
                false -> {
                    isListening = false
                    // Close the race where a widget was enabled while the check above was
                    // in flight: that onEnabled call saw isListening == true and returned early,
                    // so re-check once now that the flag is cleared.
                    if (hasWidgetsOrNull() == true) startListening()
                }
                // A failed check must not leave the flag set, or no later caller can subscribe.
                null -> isListening = false
                true -> {
                    try {
                        // Everything the widget shows, plus the scan spinner: one emission per
                        // state change from any surface (app, tile, controls, the widget itself).
                        merge(facade.visibleEntities(), repository.isScanning)
                            .debounce(DEBOUNCE_MS)
                            .collect { refreshAllWidgets() }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logger.e("WidgetUpdater", "Widget subscription stopped", null, e)
                    } finally {
                        // A subscription that ended (or failed) has to be restartable: otherwise a
                        // single failure freezes every widget on the home screen for the lifetime
                        // of the process.
                        isListening = false
                    }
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

    /** [hasWidgets] with process-startup races (unavailable host) reported as null, never thrown. */
    private suspend fun hasWidgetsOrNull(): Boolean? = try {
        hasWidgets()
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        logger.e("WidgetUpdater", "Widget presence check failed", null, e)
        null
    }

    companion object {
        /** Coalesces bursts of repository emissions; well inside the ~1-2s the widget may lag. */
        private const val DEBOUNCE_MS = 500L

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
