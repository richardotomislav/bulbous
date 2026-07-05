package com.rtapps.bulbous.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Android implementation of haptic feedback using Vibrator system service.
 *
 * Uses VibratorManager (API 31+) with fallback to legacy Vibrator.
 * Requires android.permission.VIBRATE in manifest.
 */
@SuppressLint("MissingPermission")
actual object HapticFeedback : KoinComponent {
    actual var isEnabled: Boolean = true

    private val appContext: Context by inject()

    private val vibrator: Vibrator by lazy {
        val context = appContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
    
    private fun canVibrate(): Boolean {
        return isEnabled && vibrator.hasVibrator()
    }
    
    actual fun lightFeedback() {
        if (!canVibrate()) return
        vibrator.vibrate(
            VibrationEffect.createOneShot(
                20, // 20ms
                VibrationEffect.DEFAULT_AMPLITUDE
            )
        )
    }
    
    actual fun mediumFeedback() {
        if (!canVibrate()) return
        vibrator.vibrate(
            VibrationEffect.createOneShot(
                40, // 40ms
                VibrationEffect.DEFAULT_AMPLITUDE
            )
        )
    }
    
    actual fun heavyFeedback() {
        if (!canVibrate()) return
        
        // Use predefined effect for heavy feedback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
        } else {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    80, // 80ms
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        }
    }
    
    actual fun clickFeedback() {
        if (!canVibrate()) return
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    30, // 30ms
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        }
    }
    
    actual fun tickFeedback() {
        if (!canVibrate()) return
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    10, // 10ms
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        }
    }
}



