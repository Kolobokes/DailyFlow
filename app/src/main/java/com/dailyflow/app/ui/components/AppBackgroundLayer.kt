package com.dailyflow.app.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.BackgroundPreset
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.util.BackgroundImageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalHasActiveBackground = staticCompositionLocalOf { false }

fun backgroundGradientColors(preset: BackgroundPreset, isDark: Boolean): List<Color> {
    return when (preset) {
        BackgroundPreset.AURORA_MIST -> if (isDark) {
            listOf(Color(0xFF1A1F4B), Color(0xFF28205C), Color(0xFF113049))
        } else {
            listOf(Color(0xFF9EA8FF), Color(0xFFC8B6FF), Color(0xFFA0E7E5))
        }
        BackgroundPreset.SUNSET_GLOW -> if (isDark) {
            listOf(Color(0xFF4A1D28), Color(0xFF3E223F), Color(0xFF23182E))
        } else {
            listOf(Color(0xFFFFB5A7), Color(0xFFFCD5CE), Color(0xFFF9DCC4))
        }
        BackgroundPreset.FOREST_BREEZE -> if (isDark) {
            listOf(Color(0xFF133326), Color(0xFF1A3A3A), Color(0xFF10201C))
        } else {
            listOf(Color(0xFF95D5B2), Color(0xFFB7E4C7), Color(0xFFA9DEF9))
        }
        BackgroundPreset.OCEAN_DEPTH -> if (isDark) {
            listOf(Color(0xFF0E2A3A), Color(0xFF143D59), Color(0xFF121C36))
        } else {
            listOf(Color(0xFF72EFDD), Color(0xFF80C6FF), Color(0xFFB8C0FF))
        }
        else -> emptyList()
    }
}

@Composable
fun AppBackgroundSurface(
    appearance: AppearanceSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (appearance.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CompositionLocalProvider(
        LocalHasActiveBackground provides appearance.hasActiveBackground
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (appearance.hasActiveBackground) {
                AppBackgroundLayer(
                    appearance = appearance,
                    isDarkTheme = isDark,
                    modifier = Modifier.fillMaxSize()
                )
            }
            content()
        }
    }
}

@Composable
fun AppBackgroundLayer(
    appearance: AppearanceSettings,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val useSoftwareBlur = appearance.backgroundBlurEnabled && Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    val useHardwareBlur = appearance.backgroundBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = modifier) {
        when (appearance.backgroundPreset) {
            BackgroundPreset.NONE -> Unit
            BackgroundPreset.CUSTOM_IMAGE -> {
                val path = appearance.customBackgroundPath
                val bitmap by produceState<ImageBitmap?>(
                    initialValue = null,
                    key1 = path,
                    key2 = useSoftwareBlur
                ) {
                    value = if (path.isNullOrBlank()) {
                        null
                    } else {
                        withContext(Dispatchers.IO) {
                            BackgroundImageManager.loadBitmap(path, softBlurFallback = useSoftwareBlur)?.asImageBitmap()
                        }
                    }
                }

                bitmap?.let { img ->
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (useHardwareBlur) Modifier.blur(16.dp) else Modifier)
                    )
                }
            }
            else -> {
                val colors = backgroundGradientColors(appearance.backgroundPreset, isDarkTheme)
                if (colors.size >= 2) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(colors))
                            .then(if (useHardwareBlur) Modifier.blur(12.dp) else Modifier)
                    )
                }
            }
        }

        // Readability veil (Scrim) in the active theme's background color
        if (appearance.hasActiveBackground) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.background.copy(
                            alpha = appearance.backgroundScrimAlpha.coerceIn(0.30f, 0.90f)
                        )
                    )
            )
        }
    }
}
