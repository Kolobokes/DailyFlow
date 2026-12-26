package com.dailyflow.app.ui.theme

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ThemePalette(val key: String) {
    INDIGO_FLOW("indigo_flow"),
    WARM_TERRACOTTA("warm_terracotta"),
    FOREST_SAGE("forest_sage"),
    OCEAN_TEAL("ocean_teal");

    companion object {
        fun fromKey(key: String?): ThemePalette =
            entries.firstOrNull { it.key == key } ?: INDIGO_FLOW
    }
}

enum class BackgroundPreset(val key: String) {
    NONE("none"),
    AURORA_MIST("aurora_mist"),
    SUNSET_GLOW("sunset_glow"),
    FOREST_BREEZE("forest_breeze"),
    OCEAN_DEPTH("ocean_depth"),
    CUSTOM_IMAGE("custom_image");

    companion object {
        fun fromKey(key: String?): BackgroundPreset =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class WidgetStyle(val key: String) {
    GLASS_DARK("glass_dark"),
    GLASS_LIGHT("glass_light"),
    MATCH_APP("match_app");

    companion object {
        fun fromKey(key: String?): WidgetStyle =
            entries.firstOrNull { it.key == key } ?: GLASS_DARK
    }
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.INDIGO_FLOW,
    val useDynamicColor: Boolean = false,
    val useAmoledDark: Boolean = false,
    val backgroundPreset: BackgroundPreset = BackgroundPreset.NONE,
    val customBackgroundPath: String? = null,
    val backgroundScrimAlpha: Float = 0.65f,
    val backgroundBlurEnabled: Boolean = false,
    val widgetStyle: WidgetStyle = WidgetStyle.GLASS_DARK,
    val widgetOpacity: Float = 0.84f
) {
    val hasActiveBackground: Boolean
        get() = backgroundPreset != BackgroundPreset.NONE &&
            (backgroundPreset != BackgroundPreset.CUSTOM_IMAGE || !customBackgroundPath.isNullOrBlank())
}
