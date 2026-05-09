package com.rtapps.bulbous.util

import androidx.compose.runtime.Composable

/**
 * Common BackHandler for Compose Multiplatform.
 * Handled via expect/actual to use platform-native back button interception.
 */
@Composable
expect fun AppBackHandler(enabled: Boolean = true, onBack: () -> Unit)
