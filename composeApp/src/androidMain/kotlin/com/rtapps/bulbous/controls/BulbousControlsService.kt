package com.rtapps.bulbous.controls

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
import com.rtapps.bulbous.BulbousApplication
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.WizConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import android.annotation.SuppressLint
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import java.util.concurrent.Flow as JFlow

/**
 * ControlsProviderService for exposing WiZ bulbs in the Android 11+ power-menu
 * device controls panel. Each bulb appears as a light with toggle + brightness slider.
 *
 * API Level: 30+ (ControlsProviderService)
 */
@SuppressLint("NewApi")
@RequiresApi(Build.VERSION_CODES.R)
class BulbousControlsService : ControlsProviderService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repository get() = BulbousApplication.instance.repository

    /**
     * Called when the system wants to enumerate all available controls.
     * Returns stateless Control objects for each discovered bulb.
     * Uses live Flow to ensure bulb list is up-to-date.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun createPublisherForAllAvailable(): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                repository.awaitInitialization()
                // Emit current bulbs and complete (excluding hidden ones)
                repository.bulbs.value.filter { !it.isHidden }.forEach { bulb ->
                    val subtitle = if (bulb.mac.startsWith("group_")) "Bulb Group" else bulb.ip
                    emit(Control.StatelessBuilder(bulb.mac, getPendingIntent())
                        .setTitle(bulb.displayName)
                        .setSubtitle(subtitle)
                        .setDeviceType(DeviceTypes.TYPE_LIGHT)
                        .build())
                }
            }
        )
    }

    /**
     * Called for subscribed controls — returns stateful controls with current state.
     * Provides a ToggleRangeTemplate (combined toggle + brightness slider).
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun createPublisherFor(controlIds: MutableList<String>): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                repository.awaitInitialization()
                // Watch bulb state changes and re-emit controls when they change
                repository.bulbs.collect { bulbs ->
                    controlIds.forEach { mac ->
                        val bulb = bulbs.find { it.mac == mac }
                        if (bulb != null) {
                            val isGroup = bulb.mac.startsWith("group_")
                            val subtitle = if (isGroup) {
                                if (bulb.state) "Group | On (${bulb.dimming}%)" else "Group | Off"
                            } else {
                                if (bulb.state) "On | ${bulb.dimming}%" else getString(R.string.bulb_off)
                            }
                            val control = Control.StatefulBuilder(bulb.mac, getPendingIntent())
                                .setTitle(bulb.displayName)
                                .setSubtitle(subtitle)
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
                val result = when (action) {
                    is BooleanAction -> {
                        repository.toggleBulb(controlId)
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
                consumer.accept(ControlAction.RESPONSE_FAIL)
            }
        }
    }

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

/**
 * Adapter to convert Kotlin Flow to Java Flow.Publisher (Reactive Streams).
 * Ensures proper lifecycle management and backpressure support.
 */
@RequiresApi(Build.VERSION_CODES.R)
object FlowAdapters {
    fun <T> toFlowPublisher(flow: kotlinx.coroutines.flow.Flow<T>): JFlow.Publisher<T> {
        return JFlow.Publisher { subscriber ->
            if (subscriber == null) return@Publisher
            
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            
            subscriber.onSubscribe(object : JFlow.Subscription {
                private var job: Job? = null
                
                @Synchronized
                override fun request(n: Long) {
                    if (n <= 0) {
                        subscriber.onError(IllegalArgumentException("Non-positive request"))
                        return
                    }
                    
                    if (job == null) {
                        job = scope.launch {
                            try {
                                flow.collect { value ->
                                    subscriber.onNext(value)
                                }
                                subscriber.onComplete()
                            } catch (e: Exception) {
                                if (e !is kotlinx.coroutines.CancellationException) {
                                    subscriber.onError(e)
                                }
                            }
                        }
                    }
                }
                
                @Synchronized
                override fun cancel() {
                    job?.cancel()
                    scope.cancel()
                }
            })
        }
    }
}



