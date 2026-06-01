package com.rtapps.bulbous.util

/**
 * Desktop (JVM) implementation of haptic feedback.
 * 
 * Vibration is not applicable on desktop, so all methods are no-op.
 * This allows the shared code to call haptic feedback without platform checks.
 */
actual object HapticFeedback {
    actual var isEnabled: Boolean = true
    
    actual fun lightFeedback() {
        // No vibration on desktop
    }
    
    actual fun mediumFeedback() {
        // No vibration on desktop
    }
    
    actual fun heavyFeedback() {
        // No vibration on desktop
    }
    
    actual fun clickFeedback() {
        // No vibration on desktop
    }
    
    actual fun tickFeedback() {
        // No vibration on desktop
    }
}



