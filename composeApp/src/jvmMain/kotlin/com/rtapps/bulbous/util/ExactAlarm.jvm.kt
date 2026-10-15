package com.rtapps.bulbous.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The desktop's side of [ExactAlarm]: it arms no alarms at all, so there is nothing to be allowed and
 * no screen to open. Nothing reads this on desktop anyway — the card is gated on Schedules being
 * supported, which ADR-0002 keeps Android-only.
 */
private object NoExactAlarm : ExactAlarm {
    override val allowed: StateFlow<Boolean> = MutableStateFlow(true)
    override fun request() = Unit
    override fun refresh() = Unit
}

actual fun exactAlarm(): ExactAlarm = NoExactAlarm
