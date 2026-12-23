package com.dailyflow.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun DailyFlowTheme(
    appearance: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appearance.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val baseScheme = when {
        appearance.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> when (appearance.palette) {
            ThemePalette.INDIGO_FLOW -> IndigoFlowDarkScheme
            ThemePalette.WARM_TERRACOTTA -> WarmTerracottaDarkScheme
            ThemePalette.FOREST_SAGE -> ForestSageDarkScheme
            ThemePalette.OCEAN_TEAL -> OceanTealDarkScheme
        }
        else -> when (appearance.palette) {
            ThemePalette.INDIGO_FLOW -> IndigoFlowLightScheme
            ThemePalette.WARM_TERRACOTTA -> WarmTerracottaLightScheme
            ThemePalette.FOREST_SAGE -> ForestSageLightScheme
            ThemePalette.OCEAN_TEAL -> OceanTealLightScheme
        }
    }

    val colorScheme = if (darkTheme && appearance.useAmoledDark) {
        baseScheme.toAmoledDark()
    } else {
        baseScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DailyFlowShapes,
        content = content
    )
}
