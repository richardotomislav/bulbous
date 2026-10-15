package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Glance ActionCallback for refreshing bulb discovery from the widget.
 * Triggered when the user taps the error widget to rediscover bulbs.
 * Constructed by the Glance framework, so it resolves its dependency via [KoinComponent].
 */
class RefreshAction : ActionCallback, KoinComponent {

    private val repository: BulbRepository by inject()

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            try {
                // A tap on a fresh process runs before the persisted bulbs are loaded; discovering
                // on top of an uninitialized store is what made this tap look like a no-op.
                repository.awaitInitialization()
                // Merge discovery: bulbs that miss this broadcast keep their stored name, home
                // and hidden flag instead of being wiped from the persisted list.
                repository.discoverBulbs()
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
