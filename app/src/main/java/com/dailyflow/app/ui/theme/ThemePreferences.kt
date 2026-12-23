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

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.INDIGO_FLOW,
    val useDynamicColor: Boolean = false,
    val useAmoledDark: Boolean = false
)
