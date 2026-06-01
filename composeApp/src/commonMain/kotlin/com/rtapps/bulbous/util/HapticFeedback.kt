package com.rtapps.bulbous.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cross-platform haptic feedback (vibration) interface.
 * 
 * Use this for subtle tactile feedback on user interactions.
 * On Android: uses Vibrator system service
 * On Desktop: no-op (vibration not applicable)
 */
expect object HapticFeedback {
    var isEnabled: Boolean
    
    /**
     * Provides a light haptic feedback (short, subtle vibration).
     * Use for small confirmations like button presses.
     */
    fun lightFeedback()
    
    /**
     * Provides a medium haptic feedback.
     * Use for more significant actions like toggles.
     */
    fun mediumFeedback()
    
    /**
     * Provides a heavy/strong haptic feedback.
     * Use for important confirmations or errors.
     */
    fun heavyFeedback()
    
    /**
     * Provides a selection/click-style haptic feedback.
     * This mimics the system click sound effect through vibration.
     */
    fun clickFeedback()
    
    /**
     * Provides a very brief tick feedback.
     * Ideal for dragging sliders.
     */
    fun tickFeedback()
}

val haptic: HapticFeedback get() = HapticFeedback

/**
 * Provides a two-stepped tactile feedback (e.g. for toggles).
 */
fun HapticFeedback.twoStepToggle(scope: CoroutineScope) {
    scope.launch {
        mediumFeedback()
        delay(60)
        lightFeedback()
    }
}



