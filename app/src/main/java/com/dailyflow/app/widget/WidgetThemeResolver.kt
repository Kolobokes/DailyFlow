package com.dailyflow.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import com.dailyflow.app.ui.theme.WidgetStyle
import kotlin.math.roundToInt

data class WidgetPaletteColors(
    val isDark: Boolean,
    val bgStartArgb: Int,
    val bgEndArgb: Int,
    val bgBorderArgb: Int,
    val itemCardColor: Color,
    val heroCardColor: Color,
    val heroTextColor: Color,
    val heroSubtleTextColor: Color,
    val primaryColor: Color,
    val onPrimaryColor: Color,
    val secondaryPillColor: Color,
    val onSecondaryPillColor: Color,
    val textPrimaryColor: Color,
    val textSecondaryColor: Color,
    val checkboxIdleColor: Color,
    val progressTrackArgb: Int,
    val progressFillArgb: Int
)

object WidgetThemeResolver {

    fun resolve(
        appearance: AppearanceSettings,
        isSystemDark: Boolean
    ): WidgetPaletteColors {
        val opacity = appearance.widgetOpacity.coerceIn(0.45f, 1.0f)

        val useDark = when (appearance.widgetStyle) {
            WidgetStyle.GLASS_DARK -> true
            WidgetStyle.GLASS_LIGHT -> false
            WidgetStyle.MATCH_APP -> when (appearance.themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        }

        val accent = accentForPalette(appearance.palette, useDark)
        val onAccent = if (useDark) Color(0xFF10162F) else Color.White

        return if (useDark) {
            val isAmoled = appearance.widgetStyle == WidgetStyle.MATCH_APP && appearance.useAmoledDark
            val baseStart = if (isAmoled) Color(0xFF07080C) else darkTintStart(appearance.palette)
            val baseEnd = if (isAmoled) Color(0xFF11131A) else darkTintEnd(appearance.palette)

            WidgetPaletteColors(
                isDark = true,
                bgStartArgb = baseStart.copy(alpha = opacity).toArgb(),
                bgEndArgb = baseEnd.copy(alpha = (opacity * 0.94f).coerceIn(0.42f, 1f)).toArgb(),
                bgBorderArgb = Color.White.copy(alpha = 0.14f).toArgb(),
                itemCardColor = Color.White.copy(alpha = 0.085f),
                heroCardColor = accent.copy(alpha = 0.24f),
                heroTextColor = Color(0xFFF3F5FF),
                heroSubtleTextColor = Color(0xFFCFD6F6),
                primaryColor = accent,
                onPrimaryColor = onAccent,
                secondaryPillColor = Color.White.copy(alpha = 0.13f),
                onSecondaryPillColor = Color(0xFFEBEEFA),
                textPrimaryColor = Color(0xFFF2F4FA),
                textSecondaryColor = Color(0xFFA8B0C6),
                checkboxIdleColor = Color.White.copy(alpha = 0.18f),
                progressTrackArgb = Color.White.copy(alpha = 0.14f).toArgb(),
                progressFillArgb = accent.toArgb()
            )
        } else {
            val baseStart = lightTintStart(appearance.palette)
            val baseEnd = lightTintEnd(appearance.palette)

            WidgetPaletteColors(
                isDark = false,
                bgStartArgb = baseStart.copy(alpha = opacity).toArgb(),
                bgEndArgb = baseEnd.copy(alpha = (opacity * 0.95f).coerceIn(0.42f, 1f)).toArgb(),
                bgBorderArgb = accent.copy(alpha = 0.18f).toArgb(),
                itemCardColor = Color.White.copy(alpha = (0.72f * opacity + 0.18f).coerceAtMost(0.95f)),
                heroCardColor = accent.copy(alpha = 0.15f),
                heroTextColor = Color(0xFF141933),
                heroSubtleTextColor = Color(0xFF3E4668),
                primaryColor = accent,
                onPrimaryColor = onAccent,
                secondaryPillColor = accent.copy(alpha = 0.13f),
                onSecondaryPillColor = accent,
                textPrimaryColor = Color(0xFF171B26),
                textSecondaryColor = Color(0xFF5A6175),
                checkboxIdleColor = accent.copy(alpha = 0.16f),
                progressTrackArgb = accent.copy(alpha = 0.16f).toArgb(),
                progressFillArgb = accent.toArgb()
            )
        }
    }

    private fun accentForPalette(palette: ThemePalette, dark: Boolean): Color = when (palette) {
        ThemePalette.INDIGO_FLOW -> if (dark) Color(0xFF9EACFF) else Color(0xFF3F51B5)
        ThemePalette.WARM_TERRACOTTA -> if (dark) Color(0xFFFFB59D) else Color(0xFFB85234)
        ThemePalette.FOREST_SAGE -> if (dark) Color(0xFF8FD4AE) else Color(0xFF2D6A4F)
        ThemePalette.OCEAN_TEAL -> if (dark) Color(0xFF7FD0E0) else Color(0xFF006876)
    }

    private fun darkTintStart(palette: ThemePalette): Color = when (palette) {
        ThemePalette.INDIGO_FLOW -> Color(0xFF181C2E)
        ThemePalette.WARM_TERRACOTTA -> Color(0xFF261916)
        ThemePalette.FOREST_SAGE -> Color(0xFF14221B)
        ThemePalette.OCEAN_TEAL -> Color(0xFF112128)
    }

    private fun darkTintEnd(palette: ThemePalette): Color = when (palette) {
        ThemePalette.INDIGO_FLOW -> Color(0xFF11131F)
        ThemePalette.WARM_TERRACOTTA -> Color(0xFF191210)
        ThemePalette.FOREST_SAGE -> Color(0xFF0F1713)
        ThemePalette.OCEAN_TEAL -> Color(0xFF0C151A)
    }

    private fun lightTintStart(palette: ThemePalette): Color = when (palette) {
        ThemePalette.INDIGO_FLOW -> Color(0xFFF3F5FF)
        ThemePalette.WARM_TERRACOTTA -> Color(0xFFFCF6F2)
        ThemePalette.FOREST_SAGE -> Color(0xFFF2F9F4)
        ThemePalette.OCEAN_TEAL -> Color(0xFFF1F9FB)
    }

    private fun lightTintEnd(palette: ThemePalette): Color = when (palette) {
        ThemePalette.INDIGO_FLOW -> Color(0xFFE5EAFF)
        ThemePalette.WARM_TERRACOTTA -> Color(0xFFF6E7E0)
        ThemePalette.FOREST_SAGE -> Color(0xFFE3F1E8)
        ThemePalette.OCEAN_TEAL -> Color(0xFFE0F1F5)
    }

    fun createRoundedGlassBackgroundBitmap(
        colors: WidgetPaletteColors,
        widthPx: Int = 360,
        heightPx: Int = 280,
        cornerRadiusPx: Float = 44f
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeWidth = 2.5f
        val halfStroke = strokeWidth / 2f
        val rect = RectF(halfStroke, halfStroke, widthPx - halfStroke, heightPx - halfStroke)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                0f,
                widthPx.toFloat(),
                heightPx.toFloat(),
                colors.bgStartArgb,
                colors.bgEndArgb,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = colors.bgBorderArgb
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint)

        return bitmap
    }

    fun createProgressBarBitmap(
        fraction: Float,
        trackColorArgb: Int,
        fillColorArgb: Int,
        widthPx: Int = 220,
        heightPx: Int = 14
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColorArgb
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, trackPaint)

        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            val fillW = (widthPx * clamped).roundToInt().coerceAtLeast(heightPx)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fillColorArgb
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(RectF(0f, 0f, fillW.toFloat(), heightPx.toFloat()), radius, radius, fillPaint)
        }
        return bitmap
    }
}
