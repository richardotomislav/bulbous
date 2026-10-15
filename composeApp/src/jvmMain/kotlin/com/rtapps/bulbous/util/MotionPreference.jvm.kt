package com.rtapps.bulbous.util

/** Desktop has no OS-level reduced-motion setting: never reduced. */
actual object MotionPreference {
    actual val isReduceMotionEnabled: Boolean = false
}
