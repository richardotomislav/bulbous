package com.rtapps.bulbous.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/**
 * App language override for the Ajustes "Language" setting (`AppSettings.language`).
 *
 * Compose resources build their `ResourceEnvironment` (which language file `stringResource`
 * reads) from the *platform* locale, not from a common API — see
 * https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html. This is the
 * documented per-platform escape hatch: [provides] applies the tag to the platform locale, and
 * `App.kt` keys the content on the tag so the resource environment is rebuilt from scratch.
 *
 * Nothing reads the provided value directly; it exists so the override reaches the platform
 * resource layer (Android: the `Configuration` behind `Locale.current`).
 */
expect object LocalAppLocale {
    /**
     * @param value BCP 47 language tag ("en", "es"), or null to restore the device locale.
     */
    @Composable
    infix fun provides(value: String?): ProvidedValue<*>
}
