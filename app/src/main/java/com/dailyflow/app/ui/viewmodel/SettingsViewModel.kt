package com.dailyflow.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.CalendarSyncSettings
import com.dailyflow.app.security.LanguageManager
import com.dailyflow.app.security.PrivacyManager
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.BackgroundPreset
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import com.dailyflow.app.ui.theme.WidgetStyle
import com.dailyflow.app.util.BackgroundImageManager
import com.dailyflow.app.widget.DailyFlowWidgetUpdater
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
    private val settingsManager: SettingsManager,
    private val backgroundImageManager: BackgroundImageManager,
    private val widgetUpdater: DailyFlowWidgetUpdater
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
            widgetUpdater.requestUpdate()
        }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch {
            settingsManager.setThemePalette(palette)
            widgetUpdater.requestUpdate()
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setUseDynamicColor(enabled)
            widgetUpdater.requestUpdate()
        }
    }

    fun setUseAmoledDark(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setUseAmoledDark(enabled)
            widgetUpdater.requestUpdate()
        }
    }

    fun setWidgetStyle(style: WidgetStyle) {
        viewModelScope.launch {
            settingsManager.setWidgetStyle(style)
            widgetUpdater.requestUpdate()
        }
    }

    fun setWidgetOpacity(opacity: Float) {
        viewModelScope.launch {
            settingsManager.setWidgetOpacity(opacity)
            widgetUpdater.requestUpdate()
        }
    }

    fun setBackgroundPreset(preset: BackgroundPreset) {
        viewModelScope.launch {
            settingsManager.setBackgroundPreset(preset)
        }
    }

    fun saveCustomBackground(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val savedPath = backgroundImageManager.saveBackgroundFromUri(uri)
            if (savedPath != null) {
                settingsManager.setCustomBackgroundPath(savedPath)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun clearBackground() {
        viewModelScope.launch {
            backgroundImageManager.clearCustomBackgrounds()
            settingsManager.setCustomBackgroundPath(null)
        }
    }

    fun setBackgroundScrimAlpha(alpha: Float) {
        viewModelScope.launch {
            settingsManager.setBackgroundScrimAlpha(alpha)
        }
    }

    fun setBackgroundBlurEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setBackgroundBlurEnabled(enabled)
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
