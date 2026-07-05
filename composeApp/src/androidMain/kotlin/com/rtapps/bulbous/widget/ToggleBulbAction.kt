package com.rtapps.bulbous.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.rtapps.bulbous.repository.BulbActionsFacade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Glance ActionCallback for toggling a WiZ bulb from the widget.
 * Triggered when the user taps a bulb row in the widget.
 * Constructed by the Glance framework, so it resolves its dependency via [KoinComponent].
 */
class ToggleBulbAction : ActionCallback, KoinComponent {

    companion object {
        val MAC_KEY = ActionParameters.Key<String>("bulb_mac")
    }

    private val facade: BulbActionsFacade by inject()

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val mac = parameters[MAC_KEY] ?: return

        withContext(Dispatchers.IO) {
            facade.toggleEntity(mac)
        }

        // Update the widget to reflect the new state
        BulbousWidget().update(context, glanceId)
    }
}



