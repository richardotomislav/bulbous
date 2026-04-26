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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.concurrent.Flow as JFlow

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
     * Uses live Flow to ensure bulb list is up-to-date.
     */
    override fun createPublisherForAllAvailable(): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                // Watch for bulb list changes and emit controls
                repository.bulbs.collect { bulbs ->
                    bulbs.forEach { bulb ->
                        emit(Control.StatelessBuilder(bulb.mac, getPendingIntent())
                            .setTitle(bulb.displayName)
                            .setSubtitle(bulb.ip)
                            .setDeviceType(DeviceTypes.TYPE_LIGHT)
                            .build())
                    }
                }
            }
        )
    }

    /**
     * Called for subscribed controls — returns stateful controls with current state.
     * Provides a ToggleRangeTemplate (combined toggle + brightness slider).
     */
    override fun createPublisherFor(controlIds: MutableList<String>): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                // Watch bulb state changes and re-emit controls when they change
                repository.bulbs.collect { bulbs ->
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
                            emit(control)
                        }
                    }
                }
            }
        )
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

/**
 * Adapter to convert Kotlin Flow to Java Flow.Publisher
 */
object FlowAdapters {
    fun <T> toFlowPublisher(flow: Flow<T>): JFlow.Publisher<T> {
        return JFlow.Publisher { subscriber ->
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            val job = flow
                .onEach { value -> subscriber.onNext(value) }
                .launchIn(scope)
            
            subscriber.onSubscribe(object : JFlow.Subscription {
                override fun request(n: Long) {
                    // Flow is push-based, no backpressure needed
                }
                
                override fun cancel() {
                    job.cancel()
                    scope.cancel()
                }
            })
        }
    }
}
