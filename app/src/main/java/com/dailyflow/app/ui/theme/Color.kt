package com.dailyflow.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Legacy aliases kept for compatibility if referenced elsewhere
val Purple80 = Color(0xFFBCC5FF)
val PurpleGrey80 = Color(0xFFC3C6DD)
val Pink80 = Color(0xFFE7B9D9)

val Purple40 = Color(0xFF3F51B5)
val PurpleGrey40 = Color(0xFF595E72)
val Pink40 = Color(0xFF7B4E73)

// Indigo Flow (Default Material 3 Expressive palette)
val IndigoFlowLightScheme = lightColorScheme(
    primary = Color(0xFF3F51B5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF0E1B61),
    secondary = Color(0xFF585D78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE1FF),
    onSecondaryContainer = Color(0xFF151A32),
    tertiary = Color(0xFF7A4E77),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7F6),
    onTertiaryContainer = Color(0xFF2F0C30),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF191C24),
    surface = Color(0xFFF6F7FB),
    onSurface = Color(0xFF191C24),
    surfaceVariant = Color(0xFFE2E4F0),
    onSurfaceVariant = Color(0xFF454858),
    outline = Color(0xFF75788A),
    outlineVariant = Color(0xFFC6C8D9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2F8),
    surfaceContainer = Color(0xFFEAEDF5),
    surfaceContainerHigh = Color(0xFFE4E7F1),
    surfaceContainerHighest = Color(0xFFDEE2EE)
)

val IndigoFlowDarkScheme = darkColorScheme(
    primary = Color(0xFFBCC5FF),
    onPrimary = Color(0xFF16246E),
    primaryContainer = Color(0xFF283585),
    onPrimaryContainer = Color(0xFFE0E4FF),
    secondary = Color(0xFFC1C5E3),
    onSecondary = Color(0xFF2A2F48),
    secondaryContainer = Color(0xFF3E4560),
    onSecondaryContainer = Color(0xFFDDE1FF),
    tertiary = Color(0xFFEAB5E3),
    onTertiary = Color(0xFF472146),
    tertiaryContainer = Color(0xFF60375E),
    onTertiaryContainer = Color(0xFFFFD7F6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE3E5EC),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE3E5EC),
    surfaceVariant = Color(0xFF2B2E3B),
    onSurfaceVariant = Color(0xFFC5C7D8),
    outline = Color(0xFF8F92A4),
    outlineVariant = Color(0xFF3B3E4E),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF181B23),
    surfaceContainer = Color(0xFF1D202A),
    surfaceContainerHigh = Color(0xFF252936),
    surfaceContainerHighest = Color(0xFF2F3444)
)

// Warm Terracotta palette
val WarmTerracottaLightScheme = lightColorScheme(
    primary = Color(0xFFB85234),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBD1),
    onPrimaryContainer = Color(0xFF3E0F03),
    secondary = Color(0xFF77574D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBD1),
    onSecondaryContainer = Color(0xFF2C150E),
    tertiary = Color(0xFF6B5D2F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5E1A7),
    onTertiaryContainer = Color(0xFF231A00),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF211A17),
    surface = Color(0xFFFAF8F5),
    onSurface = Color(0xFF211A17),
    surfaceVariant = Color(0xFFF2DFD9),
    onSurfaceVariant = Color(0xFF53433E),
    outline = Color(0xFF85736D),
    outlineVariant = Color(0xFFD8C2BB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F1EB),
    surfaceContainer = Color(0xFFEFEAE2),
    surfaceContainerHigh = Color(0xFFE9E2D9),
    surfaceContainerHighest = Color(0xFFE3DBD1)
)

val WarmTerracottaDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB5A0),
    onPrimary = Color(0xFF601B08),
    primaryContainer = Color(0xFF8C361D),
    onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A22),
    secondaryContainer = Color(0xFF5D4037),
    onSecondaryContainer = Color(0xFFFFDBD1),
    tertiary = Color(0xFFD8C58D),
    onTertiary = Color(0xFF3A2F05),
    tertiaryContainer = Color(0xFF52451A),
    onTertiaryContainer = Color(0xFFF5E1A7),
    background = Color(0xFF171311),
    onBackground = Color(0xFFEDE0DC),
    surface = Color(0xFF171311),
    onSurface = Color(0xFFEDE0DC),
    surfaceVariant = Color(0xFF392E2A),
    onSurfaceVariant = Color(0xFFD8C2BB),
    outline = Color(0xFFA08D87),
    outlineVariant = Color(0xFF4F413C),
    surfaceContainerLowest = Color(0xFF110D0C),
    surfaceContainerLow = Color(0xFF1F1A18),
    surfaceContainer = Color(0xFF241E1C),
    surfaceContainerHigh = Color(0xFF2E2724),
    surfaceContainerHighest = Color(0xFF39312E)
)

// Forest Sage palette
val ForestSageLightScheme = lightColorScheme(
    primary = Color(0xFF2D6A4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8EBD7),
    onPrimaryContainer = Color(0xFF072116),
    secondary = Color(0xFF4F6358),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8DA),
    onSecondaryContainer = Color(0xFF0C1F16),
    tertiary = Color(0xFF3C6472),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC0E9FA),
    onTertiaryContainer = Color(0xFF001F28),
    background = Color(0xFFF5F8F6),
    onBackground = Color(0xFF181D1A),
    surface = Color(0xFFF5F8F6),
    onSurface = Color(0xFF181D1A),
    surfaceVariant = Color(0xFFDCE5DF),
    onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707973),
    outlineVariant = Color(0xFFC0C9C2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF4F0),
    surfaceContainer = Color(0xFFE9EFEA),
    surfaceContainerHigh = Color(0xFFE3EAE5),
    surfaceContainerHighest = Color(0xFFDCE4DF)
)

val ForestSageDarkScheme = darkColorScheme(
    primary = Color(0xFF93D6B3),
    onPrimary = Color(0xFF043824),
    primaryContainer = Color(0xFF155138),
    onPrimaryContainer = Color(0xFFC8EBD7),
    secondary = Color(0xFFB6CCBF),
    onSecondary = Color(0xFF22352B),
    secondaryContainer = Color(0xFF384B41),
    onSecondaryContainer = Color(0xFFD2E8DA),
    tertiary = Color(0xFFA4CDDD),
    onTertiary = Color(0xFF063542),
    tertiaryContainer = Color(0xFF234C5A),
    onTertiaryContainer = Color(0xFFC0E9FA),
    background = Color(0xFF101512),
    onBackground = Color(0xFFDFE4E0),
    surface = Color(0xFF101512),
    onSurface = Color(0xFFDFE4E0),
    surfaceVariant = Color(0xFF28322C),
    onSurfaceVariant = Color(0xFFC0C9C2),
    outline = Color(0xFF8A938D),
    outlineVariant = Color(0xFF3B453F),
    surfaceContainerLowest = Color(0xFF0B0F0D),
    surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B221E),
    surfaceContainerHigh = Color(0xFF242C27),
    surfaceContainerHighest = Color(0xFF2E3731)
)

// Ocean Teal palette
val OceanTealLightScheme = lightColorScheme(
    primary = Color(0xFF006876),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBBEBF5),
    onPrimaryContainer = Color(0xFF001F25),
    secondary = Color(0xFF4A6268),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE7EE),
    onSecondaryContainer = Color(0xFF051F24),
    tertiary = Color(0xFF535D7E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDBE1FF),
    onTertiaryContainer = Color(0xFF0F1A37),
    background = Color(0xFFF4F8F9),
    onBackground = Color(0xFF171C1E),
    surface = Color(0xFFF4F8F9),
    onSurface = Color(0xFF171C1E),
    surfaceVariant = Color(0xFFDBE4E7),
    onSurfaceVariant = Color(0xFF3F484B),
    outline = Color(0xFF6F797B),
    outlineVariant = Color(0xFFBFC8CB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF4F6),
    surfaceContainer = Color(0xFFE8EFF1),
    surfaceContainerHigh = Color(0xFFE2E9EC),
    surfaceContainerHighest = Color(0xFFDCE4E7)
)

val OceanTealDarkScheme = darkColorScheme(
    primary = Color(0xFF84D3E2),
    onPrimary = Color(0xFF00363E),
    primaryContainer = Color(0xFF004E59),
    onPrimaryContainer = Color(0xFFBBEBF5),
    secondary = Color(0xFFB1CBD2),
    onSecondary = Color(0xFF1C3439),
    secondaryContainer = Color(0xFF334A50),
    onSecondaryContainer = Color(0xFFCDE7EE),
    tertiary = Color(0xFFBBC5EB),
    onTertiary = Color(0xFF252F4D),
    tertiaryContainer = Color(0xFF3C4665),
    onTertiaryContainer = Color(0xFFDBE1FF),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFDEE3E5),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFDEE3E5),
    surfaceVariant = Color(0xFF273134),
    onSurfaceVariant = Color(0xFFBFC8CB),
    outline = Color(0xFF899295),
    outlineVariant = Color(0xFF3A4447),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF161C1E),
    surfaceContainer = Color(0xFF1A2124),
    surfaceContainerHigh = Color(0xFF232B2E),
    surfaceContainerHighest = Color(0xFF2D3639)
)

fun ThemePalette.previewSwatch(): Color = when (this) {
    ThemePalette.INDIGO_FLOW -> Color(0xFF3F51B5)
    ThemePalette.WARM_TERRACOTTA -> Color(0xFFB85234)
    ThemePalette.FOREST_SAGE -> Color(0xFF2D6A4F)
    ThemePalette.OCEAN_TEAL -> Color(0xFF006876)
}

fun ColorScheme.toAmoledDark(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0D12),
    surfaceContainer = Color(0xFF12151C),
    surfaceContainerHigh = Color(0xFF1A1E27),
    surfaceContainerHighest = Color(0xFF232834)
)

// Category colors
val WorkColor = Color(0xFF4F6AF5)
val PersonalColor = Color(0xFF10B981)
val HealthColor = Color(0xFFF59E0B)
val EducationColor = Color(0xFF8B5CF6)
val FinanceColor = Color(0xFFEC4899)
val DefaultColor = Color(0xFF64748B)

// Priority colors
val HighPriorityColor = Color(0xFFEF4444)
val MediumPriorityColor = Color(0xFFF59E0B)
val LowPriorityColor = Color(0xFF10B981)

// Status colors
val CompletedColor = Color(0xFF10B981)
val PendingColor = Color(0xFF4F6AF5)
val OverdueColor = Color(0xFFEF4444)
val CancelledColor = Color(0xFF94A3B8)
