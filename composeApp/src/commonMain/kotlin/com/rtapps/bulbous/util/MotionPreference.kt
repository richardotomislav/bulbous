package com.rtapps.bulbous.util

/**
 * Platform accessibility preference: "reduce motion" / "remove animations".
 *
 * On Android this is the system animator duration scale (what Compose itself feeds into
 * animation durations); on desktop there is no OS setting and it is always false.
 */
expect object MotionPreference {
    val isReduceMotionEnabled: Boolean
}
