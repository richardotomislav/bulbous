package com.rtapps.bulbous.util

import androidx.compose.runtime.Composable

/**
 * Keeps the platform's status/navigation bar icons legible for the APP's theme. Android calls
 * `enableEdgeToEdge()` in `MainActivity`, which picks the icon colour from the SYSTEM's dark mode:
 * when the app's own theme disagrees with it (app light while the system is dark), the clock and
 * the status icons are drawn white on the app's light background and disappear. The root calls
 * this with the app's resolved theme, so the bars follow the app and not the system.
 */
@Composable
expect fun SystemBarAppearance(darkTheme: Boolean)
