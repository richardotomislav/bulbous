package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.rtapps.bulbous.BulbousApplication
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Glance ActionCallback for refreshing bulb discovery from the widget.
 * Triggered when the user taps the error widget to rediscover bulbs.
 */
class RefreshAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val repository = BulbousApplication.instance.repository
        
        withContext(Dispatchers.IO) {
            try {
                repository.discoverBulbs(forceRefresh = true)
                AppLogger("App", true).i("RefreshAction", "Manual bulb discovery triggered from widget")
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger("App", true).e("RefreshAction", "Failed to discover bulbs", null, e)
            }
        }

        // Update the widget to reflect the new state
        BulbousWidget().update(context, glanceId)
    }
}



