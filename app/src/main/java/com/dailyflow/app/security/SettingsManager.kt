package com.dailyflow.app.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dailyflow.app.calendar.CalendarSyncSettings
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.BackgroundPreset
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import com.dailyflow.app.ui.theme.WidgetStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    private val backgroundPresetKey = stringPreferencesKey("background_preset")
    private val customBackgroundPathKey = stringPreferencesKey("custom_background_path")
    private val backgroundScrimAlphaKey = floatPreferencesKey("background_scrim_alpha")
    private val backgroundBlurEnabledKey = booleanPreferencesKey("background_blur_enabled")
    private val widgetStyleKey = stringPreferencesKey("widget_style")
    private val widgetOpacityKey = floatPreferencesKey("widget_opacity")
    private val calendarSyncEnabledKey = booleanPreferencesKey("calendar_sync_enabled")
    private val calendarSelectedIdsKey = stringSetPreferencesKey("calendar_selected_ids")
    private val calendarDefaultExportIdKey = longPreferencesKey("calendar_default_export_id")
    private val defaultCategoriesSeededKey = booleanPreferencesKey("default_categories_seeded")

    val defaultReminderMinutes: Flow<Int> = context.settingsDataStore.data.map {
        it[defaultReminderMinutesKey] ?: 60
    }

    val appearanceSettings: Flow<AppearanceSettings> = context.settingsDataStore.data.map { prefs ->
        AppearanceSettings(
            themeMode = ThemeMode.fromKey(prefs[themeModeKey]),
            palette = ThemePalette.fromKey(prefs[themePaletteKey]),
            useDynamicColor = prefs[useDynamicColorKey] ?: false,
            useAmoledDark = prefs[useAmoledDarkKey] ?: false,
            backgroundPreset = BackgroundPreset.fromKey(prefs[backgroundPresetKey]),
            customBackgroundPath = prefs[customBackgroundPathKey]?.takeIf { it.isNotBlank() },
            backgroundScrimAlpha = (prefs[backgroundScrimAlphaKey] ?: 0.65f).coerceIn(0.30f, 0.90f),
            backgroundBlurEnabled = prefs[backgroundBlurEnabledKey] ?: false,
            widgetStyle = WidgetStyle.fromKey(prefs[widgetStyleKey]),
            widgetOpacity = (prefs[widgetOpacityKey] ?: 0.84f).coerceIn(0.45f, 1.0f)
        )
    }

    val calendarSyncSettings: Flow<CalendarSyncSettings> = context.settingsDataStore.data.map { prefs ->
        val rawIds = prefs[calendarSelectedIdsKey] ?: emptySet()
        val parsedIds = rawIds.mapNotNull { it.toLongOrNull() }.toSet()
        val exportId = prefs[calendarDefaultExportIdKey]?.takeIf { it > 0L }
        CalendarSyncSettings(
            isEnabled = prefs[calendarSyncEnabledKey] ?: false,
            selectedCalendarIds = parsedIds,
            defaultExportCalendarId = exportId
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

    suspend fun setBackgroundPreset(preset: BackgroundPreset) {
        context.settingsDataStore.edit {
            it[backgroundPresetKey] = preset.key
        }
    }

    suspend fun setCustomBackgroundPath(path: String?) {
        context.settingsDataStore.edit {
            if (path.isNullOrBlank()) {
                it.remove(customBackgroundPathKey)
                it[backgroundPresetKey] = BackgroundPreset.NONE.key
            } else {
                it[customBackgroundPathKey] = path
                it[backgroundPresetKey] = BackgroundPreset.CUSTOM_IMAGE.key
            }
        }
    }

    suspend fun setBackgroundScrimAlpha(alpha: Float) {
        context.settingsDataStore.edit {
            it[backgroundScrimAlphaKey] = alpha.coerceIn(0.30f, 0.90f)
        }
    }

    suspend fun setBackgroundBlurEnabled(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[backgroundBlurEnabledKey] = enabled
        }
    }

    suspend fun setWidgetStyle(style: WidgetStyle) {
        context.settingsDataStore.edit {
            it[widgetStyleKey] = style.key
        }
    }

    suspend fun setWidgetOpacity(opacity: Float) {
        context.settingsDataStore.edit {
            it[widgetOpacityKey] = opacity.coerceIn(0.45f, 1.0f)
        }
    }

    suspend fun setCalendarSyncEnabled(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[calendarSyncEnabledKey] = enabled
        }
    }

    suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        context.settingsDataStore.edit {
            it[calendarSelectedIdsKey] = ids.map { id -> id.toString() }.toSet()
        }
    }

    suspend fun toggleSelectedCalendarId(id: Long) {
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[calendarSelectedIdsKey] ?: emptySet()).toMutableSet()
            val key = id.toString()
            if (key in current) current.remove(key) else current.add(key)
            prefs[calendarSelectedIdsKey] = current
        }
    }

    suspend fun setDefaultExportCalendarId(calendarId: Long?) {
        context.settingsDataStore.edit {
            it[calendarDefaultExportIdKey] = calendarId ?: -1L
        }
    }

    suspend fun isDefaultCategoriesSeeded(): Boolean {
        return context.settingsDataStore.data.map { it[defaultCategoriesSeededKey] ?: false }.first()
    }

    suspend fun markDefaultCategoriesSeeded() {
        context.settingsDataStore.edit {
            it[defaultCategoriesSeededKey] = true
        }
    }
}
