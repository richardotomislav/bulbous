package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The desktop's side of [BatteryExemption]: there is no battery optimization to lift and no
 * battery-optimization screen to open, so the app is reported exempt and both calls are no-ops.
 * Nothing reads this on desktop anyway — the card is gated on Schedules being supported, which
 * ADR-0002 keeps Android-only.
 */
private object NoBatteryOptimization : BatteryExemption {
    override val exempt: StateFlow<Boolean> = MutableStateFlow(true)
    override fun request() = Unit
    override fun refresh() = Unit
}

actual fun batteryExemption(): BatteryExemption = NoBatteryOptimization
