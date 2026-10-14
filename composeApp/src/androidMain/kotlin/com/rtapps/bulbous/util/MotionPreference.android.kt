package com.rtapps.bulbous.util

import android.content.Context
import android.provider.Settings
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Android implementation of [MotionPreference]: the system animator duration scale.
 * Zero means the user turned animations off (Developer options -> Animator duration scale,
 * or the accessibility "Remove animations" toggle).
 */
actual object MotionPreference : KoinComponent {
    private val appContext: Context by inject()

    actual val isReduceMotionEnabled: Boolean
        get() = Settings.Global.getFloat(
            appContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
}
