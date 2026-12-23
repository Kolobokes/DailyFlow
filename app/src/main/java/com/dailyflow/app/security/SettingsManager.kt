package com.dailyflow.app.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val defaultReminderMinutesKey = intPreferencesKey("default_reminder_minutes")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val themePaletteKey = stringPreferencesKey("theme_palette")
    private val useDynamicColorKey = booleanPreferencesKey("use_dynamic_color")
    private val useAmoledDarkKey = booleanPreferencesKey("use_amoled_dark")

    val defaultReminderMinutes: Flow<Int> = context.settingsDataStore.data.map {
        it[defaultReminderMinutesKey] ?: 60
    }

    val appearanceSettings: Flow<AppearanceSettings> = context.settingsDataStore.data.map { prefs ->
        AppearanceSettings(
            themeMode = ThemeMode.fromKey(prefs[themeModeKey]),
            palette = ThemePalette.fromKey(prefs[themePaletteKey]),
            useDynamicColor = prefs[useDynamicColorKey] ?: false,
            useAmoledDark = prefs[useAmoledDarkKey] ?: false
        )
    }

    suspend fun setDefaultReminderMinutes(minutes: Int) {
        context.settingsDataStore.edit {
            it[defaultReminderMinutesKey] = minutes
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit {
            it[themeModeKey] = mode.key
        }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.settingsDataStore.edit {
            it[themePaletteKey] = palette.key
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[useDynamicColorKey] = enabled
        }
    }

    suspend fun setUseAmoledDark(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[useAmoledDarkKey] = enabled
        }
    }
}
