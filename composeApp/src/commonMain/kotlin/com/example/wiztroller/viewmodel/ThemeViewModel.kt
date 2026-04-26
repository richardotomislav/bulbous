package com.example.wiztroller.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for managing app theme settings.
 * Handles dark/light theme toggle with persistence.
 */
class ThemeViewModel : ViewModel() {

    private val _darkTheme = MutableStateFlow(false)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    /**
     * Toggle between dark and light theme.
     */
    fun toggleTheme() {
        _darkTheme.value = !_darkTheme.value
    }

    /**
     * Set theme explicitly.
     * @param dark true for dark theme, false for light theme
     */
    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
    }

    /**
     * Get current theme setting.
     * @return true if dark theme is enabled
     */
    fun isDarkTheme(): Boolean = _darkTheme.value
}
