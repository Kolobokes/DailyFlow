package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.CalendarSyncSettings
import com.dailyflow.app.security.LanguageManager
import com.dailyflow.app.security.PrivacyManager
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val privacyManager: PrivacyManager,
    private val languageManager: LanguageManager,
    private val settingsManager: SettingsManager
) : ViewModel() {

    val privacyAccepted: StateFlow<Boolean> = privacyManager.privacyAccepted
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val currentLanguage: StateFlow<String> = languageManager.language
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "ru"
        )

    val appearanceSettings: StateFlow<AppearanceSettings> = settingsManager.appearanceSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppearanceSettings()
        )

    val calendarSyncSettings: StateFlow<CalendarSyncSettings> = settingsManager.calendarSyncSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CalendarSyncSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsManager.setThemeMode(mode)
        }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch {
            settingsManager.setThemePalette(palette)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setUseDynamicColor(enabled)
        }
    }

    fun setUseAmoledDark(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setUseAmoledDark(enabled)
        }
    }

    fun acceptPrivacyPolicy() {
        viewModelScope.launch {
            privacyManager.acceptPrivacyPolicy()
        }
    }

    fun getPrivacyPolicyUrl(): String {
        return privacyManager.getPrivacyPolicyUrl()
    }

    fun getTermsOfServiceUrl(): String {
        return privacyManager.getTermsOfServiceUrl()
    }

    fun getDataExportInstructions(): String {
        return privacyManager.getDataExportInstructions()
    }
}
