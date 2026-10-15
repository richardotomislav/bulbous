package com.rtapps.bulbous.controls

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.controls.Control
import android.service.controls.ControlsProviderService
import android.service.controls.DeviceTypes
import android.service.controls.actions.BooleanAction
import android.service.controls.actions.ControlAction
import android.service.controls.actions.FloatAction
import android.service.controls.templates.ControlButton
import android.service.controls.templates.RangeTemplate
import android.service.controls.templates.ToggleRangeTemplate
import androidx.annotation.RequiresApi
import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.jdk9.asPublisher
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.Flow as JFlow

/**
 * ControlsProviderService exposing the active home's bulbs and rooms in the Android 11+ power-menu
 * device controls panel. Each entity appears as a light with a toggle button plus brightness
 * slider; the toggle button's action description is what TalkBack reads for the control.
 *
 * The visible set comes from [BulbActionsFacade]; the repository is only used for the brightness
 * writes, which the facade deliberately does not own.
 *
 * API Level: 30+ (ControlsProviderService)
 */
@SuppressLint("NewApi")
@RequiresApi(Build.VERSION_CODES.R)
class BulbousControlsService : ControlsProviderService(), KoinComponent {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val facade: BulbActionsFacade by inject()
    // setBrightness (FloatAction, slider drag) isn't part of the facade's toggle/filter surface —
    // the facade intentionally only owns toggle + visibility filtering (see BulbActionsFacade doc).
    private val repository: BulbRepository by inject()

    /**
     * Called when the system wants to enumerate all available controls.
     * Returns stateless Control objects for each discovered bulb.
     * Uses live Flow to ensure bulb list is up-to-date.
     *
     * Converted to `java.util.concurrent.Flow.Publisher` via kotlinx-coroutines-jdk9's
     * [asPublisher] — replaces a ~40-line hand-rolled adapter that leaked a fresh
     * `CoroutineScope` per subscription without ever cancelling it on unsubscribe.
     * `asPublisher` runs on [serviceScope] and cancels its per-subscription collection job when
     * the platform calls `Subscription.cancel()`, so no scope is ever leaked here.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun createPublisherForAllAvailable(): JFlow.Publisher<Control> {
        return controlsFlow {
            facade.awaitReady()
            // Emit current bulbs and complete (excluding hidden ones)
            facade.visibleEntitiesNow().forEach { bulb ->
                emit(Control.StatelessBuilder(bulb.mac, getPendingIntent())
                    .setTitle(bulb.displayName)
                    // State wording, never the LAN IP: this card is visible on the lock screen.
                    .setSubtitle(subtitleFor(bulb))
                    .setDeviceType(DeviceTypes.TYPE_LIGHT)
                    .build())
            }
        }
    }

    /**
     * Called for subscribed controls — returns stateful controls with current state.
     * Provides a ToggleRangeTemplate (combined toggle + brightness slider).
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun createPublisherFor(controlIds: MutableList<String>): JFlow.Publisher<Control> {
        return controlsFlow {
            facade.awaitReady()
            // Watch bulb state changes and re-emit controls when they change
            facade.visibleEntities().collect { bulbs ->
                controlIds.forEach { mac ->
                    val bulb = bulbs.find { it.mac == mac }
                    if (bulb != null) {
                        val control = Control.StatefulBuilder(bulb.mac, getPendingIntent())
                            .setTitle(bulb.displayName)
                            .setSubtitle(subtitleFor(bulb))
                            .setDeviceType(DeviceTypes.TYPE_LIGHT)
                            // An unreachable bulb's cached state is not a state: reporting STATUS_OK
                            // showed a live-looking control that could only fail when touched.
                            .setStatus(
                                if (bulb.isOnline) Control.STATUS_OK else Control.STATUS_DISABLED
                            )
                            .setControlTemplate(
                                ToggleRangeTemplate(
                                    "toggle_range_${bulb.mac}",
                                    // The button's action description is the label TalkBack reads
                                    // ("Turn off"), so it must be text, not the raw boolean.
                                    ControlButton(
                                        bulb.state,
                                        getString(
                                            if (bulb.state) R.string.action_turn_off
                                            else R.string.action_turn_on
                                        )
                                    ),
                                    RangeTemplate(
                                        "range_${bulb.mac}",
                                        WizConstants.MIN_DIMMING.toFloat(),
                                        WizConstants.MAX_DIMMING.toFloat(),
                                        bulb.dimming.toFloat(),
                                        1f,
                                        "%,.0f%%"
                                    )
                                )
                            )
                            .build()
                        emit(control)
                    }
                }
            }
        }
    }

    /**
     * The state wording the panel shows under a control's name. Bulb dimming only: a Room's
     * brightness is an average of its members, so it never prints one.
     */
    private fun subtitleFor(bulb: WizBulb): String = when {
        !bulb.isOnline -> getString(R.string.bulb_offline)
        bulb.isRoom && bulb.state -> getString(R.string.controls_room_on_subtitle, bulb.dimming)
        bulb.isRoom -> getString(R.string.controls_room_off_subtitle)
        bulb.state -> getString(R.string.controls_bulb_on_subtitle, bulb.dimming)
        else -> getString(R.string.bulb_off)
    }

    /**
     * Called when the user interacts with a control (toggle or slider).
     */
    override fun performControlAction(
        controlId: String,
        action: ControlAction,
        consumer: java.util.function.Consumer<Int>
    ) {
        serviceScope.launch {
            try {
                val result = when (action) {
                    is BooleanAction -> {
                        facade.toggleEntity(controlId)
                    }
                    is FloatAction -> {
                        repository.setBrightness(controlId, action.newValue.toInt())
                    }
                    else -> Result.failure(IllegalArgumentException("Unsupported action"))
                }

                if (result.isSuccess) {
                    consumer.accept(ControlAction.RESPONSE_OK)
                } else {
                    consumer.accept(ControlAction.RESPONSE_FAIL)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger("Controls").w("BulbousControlsService", "Control action failed: ${e.message}")
                consumer.accept(ControlAction.RESPONSE_FAIL)
            }
        }
    }

    /**
     * Builds a `java.util.concurrent.Flow.Publisher` from a Kotlin [Flow] using
     * kotlinx-coroutines-jdk9's [asPublisher], collected on [serviceScope] so cancellation of the
     * returned `Subscription` cancels the underlying collection job (no leaked scope per
     * subscription, unlike the previous hand-rolled `FlowAdapters` object).
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun controlsFlow(block: suspend FlowCollector<Control>.() -> Unit): JFlow.Publisher<Control> =
        flow(block).asPublisher(serviceScope.coroutineContext)

    private fun getPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}


