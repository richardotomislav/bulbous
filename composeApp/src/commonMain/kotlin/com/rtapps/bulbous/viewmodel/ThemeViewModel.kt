package com.rtapps.bulbous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.repository.BulbRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Theme settings are plain fields of [AppSettings] — this class only exposes them for the theme
 * picker and funnels every change through the repository's serialized settings update, so it can
 * never resurrect a stale copy of the other settings (see [BulbRepository.updateSettings]).
 */
class ThemeViewModel(private val repository: BulbRepository) : ViewModel() {

    val darkTheme: StateFlow<Boolean> = repository.settings
        .map { it.darkTheme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.settings.value.darkTheme)

    val followSystem: StateFlow<Boolean> = repository.settings
        .map { it.followSystem }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.settings.value.followSystem)

    /**
     * Toggle between dark and light theme.
     */
    fun toggleTheme() = updateSettings { it.copy(darkTheme = !it.darkTheme, followSystem = false) }

    /**
     * Set theme explicitly.
     * @param dark true for dark theme, false for light theme
     */
    fun setDarkTheme(dark: Boolean) = updateSettings { it.copy(darkTheme = dark, followSystem = false) }

    /**
     * Toggle "Follow System Theme" setting.
     */
    fun setFollowSystem(follow: Boolean) = updateSettings { it.copy(followSystem = follow) }

    /**
     * Reset theme to default (System Follow).
     */
    fun resetToDefault() = updateSettings { it.copy(darkTheme = false, followSystem = true) }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }
}
