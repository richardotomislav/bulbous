package com.rtapps.bulbous.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.rtapps.bulbous.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.context.GlobalContext

/**
 * Android's side of [BatteryExemption]: the `PowerManager` read, and the two system screens that
 * can change it. Read eagerly in the constructor so the first composition already knows whether the
 * card belongs on screen; [refresh] is what the Programaciones card calls when it resumes.
 */
class AndroidBatteryExemption(private val context: Context) : BatteryExemption {

    private val power: PowerManager? = context.getSystemService(PowerManager::class.java)
    private val logger = AppLogger("BatteryExemption")
    private val _exempt = MutableStateFlow(exemptFromSystem())

    override val exempt: StateFlow<Boolean> = _exempt.asStateFlow()

    override fun refresh() {
        _exempt.value = exemptFromSystem()
    }

    /**
     * The direct dialog is the ask the card promises. An OEM that drops the action resolves nothing
     * (and on API 30+ `resolveActivity` would also be filtered by package visibility, so the failure
     * is caught where it actually happens): the battery-optimization list is then the surface that
     * can still flip the same switch, and a build without either screen logs rather than pretending
     * the tap did something.
     */
    override fun request() {
        val activity = MainActivity.instance ?: return
        try {
            activity.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        } catch (e: ActivityNotFoundException) {
            logger.w("request", "no battery dialog for ${context.packageName}: ${e.message}")
            try {
                activity.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (fallback: ActivityNotFoundException) {
                logger.e("request", "no battery-optimization surface at all", null, fallback)
            }
        }
    }

    private fun exemptFromSystem(): Boolean =
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
}

actual fun batteryExemption(): BatteryExemption =
    GlobalContext.get().get<AndroidBatteryExemption>()
