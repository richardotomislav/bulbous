package com.example.wiztroller.controls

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
import com.example.wiztroller.MainActivity
import com.example.wiztroller.WizApplication
import com.example.wiztroller.model.WizConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.Flow
import java.util.function.Consumer

/**
 * ControlsProviderService for exposing WiZ bulbs in the Android 11+ power-menu
 * device controls panel. Each bulb appears as a light with toggle + brightness slider.
 *
 * API Level: 30+ (ControlsProviderService)
 */
@RequiresApi(Build.VERSION_CODES.R)
class WizControlsService : ControlsProviderService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repository get() = WizApplication.instance.repository

    /**
     * Called when the system wants to enumerate all available controls.
     * Returns stateless Control objects for each discovered bulb.
     */
    override fun createPublisherForAllAvailable(): Flow.Publisher<Control> {
        return Flow.Publisher { subscriber ->
            subscriber.onSubscribe(object : Flow.Subscription {
                override fun request(n: Long) {
                    serviceScope.launch {
                        try {
                            repository.bulbs.value.forEach { bulb ->
                                val control = Control.StatelessBuilder(bulb.mac, getPendingIntent())
                                    .setTitle(bulb.displayName)
                                    .setSubtitle(bulb.ip)
                                    .setDeviceType(DeviceTypes.TYPE_LIGHT)
                                    .build()
                                subscriber.onNext(control)
                            }
                            subscriber.onComplete()
                        } catch (e: Exception) {
                            subscriber.onError(e)
                        }
                    }
                }

                override fun cancel() {}
            })
        }
    }

    /**
     * Called for subscribed controls — returns stateful controls with current state.
     * Provides a ToggleRangeTemplate (combined toggle + brightness slider).
     */
    override fun createPublisherFor(controlIds: MutableList<String>): Flow.Publisher<Control> {
        return Flow.Publisher { subscriber ->
            subscriber.onSubscribe(object : Flow.Subscription {
                override fun request(n: Long) {
                    serviceScope.launch {
                        try {
                            // First, refresh all requested bulbs
                            controlIds.forEach { mac ->
                                repository.refreshBulb(mac)
                            }

                            // Then emit stateful controls
                            val bulbs = repository.bulbs.value
                            controlIds.forEach { mac ->
                                val bulb = bulbs.find { it.mac == mac }
                                if (bulb != null) {
                                    val control = Control.StatefulBuilder(bulb.mac, getPendingIntent())
                                        .setTitle(bulb.displayName)
                                        .setSubtitle(
                                            if (bulb.state) "${bulb.dimming}%" else "Off"
                                        )
                                        .setDeviceType(DeviceTypes.TYPE_LIGHT)
                                        .setStatus(Control.STATUS_OK)
                                        .setControlTemplate(
                                            ToggleRangeTemplate(
                                                "toggle_range_${bulb.mac}",
                                                ControlButton(bulb.state, bulb.state.toString()),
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
                                    subscriber.onNext(control)
                                }
                            }
                            subscriber.onComplete()
                        } catch (e: Exception) {
                            subscriber.onError(e)
                        }
                    }
                }

                override fun cancel() {}
            })
        }
    }

    /**
     * Called when the user interacts with a control (toggle or slider).
     */
    override fun performControlAction(
        controlId: String,
        action: ControlAction,
        consumer: Consumer<Int>
    ) {
        serviceScope.launch {
            try {
                when (action) {
                    is BooleanAction -> {
                        repository.toggleBulb(controlId)
                    }
                    is FloatAction -> {
                        repository.setBrightness(controlId, action.newValue.toInt())
                    }
                }
                consumer.accept(ControlAction.RESPONSE_OK)
            } catch (e: Exception) {
                consumer.accept(ControlAction.RESPONSE_FAIL)
            }
        }
    }

    private fun getPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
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
