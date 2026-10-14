package com.rtapps.bulbous.util

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

actual object LocalAppLocale {
    private var deviceLocale: Locale? = null

    // Configuration.setLocale/updateConfiguration are the documented Android side of the
    // Compose-resources locale override; no non-deprecated replacement applies resources to a
    // subtree without recreating the Activity.
    @Suppress("DEPRECATION")
    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val configuration = LocalConfiguration.current
        if (deviceLocale == null) deviceLocale = Locale.getDefault()
        val locale = if (value == null) deviceLocale!! else Locale(value)
        Locale.setDefault(locale)
        configuration.setLocale(locale)
        val resources = LocalContext.current.resources
        resources.updateConfiguration(configuration, resources.displayMetrics)
        return LocalConfiguration.provides(configuration)
    }
}
