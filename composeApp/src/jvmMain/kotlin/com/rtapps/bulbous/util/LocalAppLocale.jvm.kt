package com.rtapps.bulbous.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

actual object LocalAppLocale {
    // Desktop Compose reads the locale from Locale.getDefault() on every composition, so
    // setting it here is what actually switches the resources; the local mirrors it for readers.
    private val local = staticCompositionLocalOf { Locale.getDefault().toString() }
    private var deviceLocale: Locale? = null

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        if (deviceLocale == null) deviceLocale = Locale.getDefault()
        val locale = if (value == null) deviceLocale!! else Locale.forLanguageTag(value)
        Locale.setDefault(locale)
        return local.provides(locale.toString())
    }
}
