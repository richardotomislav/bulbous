package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.rtapps.bulbous.BulbousApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Glance ActionCallback for toggling a WiZ bulb from the widget.
 * Triggered when the user taps a bulb row in the widget.
 */
class ToggleBulbAction : ActionCallback {

    companion object {
        val MAC_KEY = ActionParameters.Key<String>("bulb_mac")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val mac = parameters[MAC_KEY] ?: return
        val repository = BulbousApplication.instance.repository

        withContext(Dispatchers.IO) {
            repository.toggleBulb(mac)
        }

        // Update the widget to reflect the new state
        BulbousWidget().update(context, glanceId)
    }
}



