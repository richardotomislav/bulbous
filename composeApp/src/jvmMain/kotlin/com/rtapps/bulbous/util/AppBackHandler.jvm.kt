package com.rtapps.bulbous.util

import androidx.compose.runtime.Composable

@Composable
actual fun AppBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop doesn't have a system back button like Android.
    // Navigation is usually handled via UI buttons or Escape key (which can be handled via onPreviewKeyEvent).
}
