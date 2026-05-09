package com.rtapps.bulbous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.repository.core.BulbPersistence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for managing app theme settings.
 * Handles dark/light theme toggle with persistence.
 */
class ThemeViewModel(private val persistence: BulbPersistence? = null) : ViewModel() {

    private val _darkTheme = MutableStateFlow(false)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _followSystem = MutableStateFlow(true)
    val followSystem: StateFlow<Boolean> = _followSystem.asStateFlow()
    
    private val _enableMeshNetworking = MutableStateFlow(false)
    val enableMeshNetworking: StateFlow<Boolean> = _enableMeshNetworking.asStateFlow()

    init {
        // Load settings from persistence
        viewModelScope.launch {
            persistence?.loadSettings()?.onSuccess { settings ->
                _darkTheme.value = settings.darkTheme
                _followSystem.value = settings.followSystem
                _enableMeshNetworking.value = settings.enableMeshNetworking
            }
        }
    }

    /**
     * Toggle between dark and light theme.
     */
    fun toggleTheme() {
        _darkTheme.value = !_darkTheme.value
        _followSystem.value = false
        saveSettings()
    }

    /**
     * Set theme explicitly.
     * @param dark true for dark theme, false for light theme
     */
    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
        _followSystem.value = false
        saveSettings()
    }

    /**
     * Toggle "Follow System Theme" setting.
     */
    fun setFollowSystem(follow: Boolean) {
        _followSystem.value = follow
        saveSettings()
    }
    
    /**
     * Toggle "Enable Mesh Networking" setting.
     */
    fun setEnableMeshNetworking(enabled: Boolean) {
        _enableMeshNetworking.value = enabled
        saveSettings()
    }

    /**
     * Reset theme to default (System Follow).
     */
    fun resetToDefault() {
        _darkTheme.value = false
        _followSystem.value = true
        _enableMeshNetworking.value = false
        saveSettings()
    }

    private fun saveSettings() {
        viewModelScope.launch {
            persistence?.saveSettings(
                AppSettings(
                    darkTheme = _darkTheme.value,
                    followSystem = _followSystem.value,
                    enableMeshNetworking = _enableMeshNetworking.value
                )
            )
        }
    }

    /**
     * Get current theme setting.
     * @return true if dark theme is enabled
     */
    fun isDarkTheme(): Boolean = _darkTheme.value
}



