package com.dailyflow.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CategoryIconRegistry
import com.dailyflow.app.ui.theme.CategoryVisualMath

@Composable
fun isAppInDarkTheme(): Boolean {
    return MaterialTheme.colorScheme.background.luminance() < 0.5f
}

/**
 * Renders either an Emoji or the exact Material vector from [CategoryIconRegistry].
 */
@Composable
fun CategoryIcon(
    iconKey: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescription: String? = null
) {
    val emoji = remember(iconKey) { CategoryVisualMath.extractEmoji(iconKey) }
    if (emoji != null) {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emoji,
                fontSize = (size.value * 0.78f).sp,
                maxLines = 1
            )
        }
    } else {
        Icon(
            imageVector = CategoryIconRegistry.resolveVector(iconKey),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}

/**
 * Tonal rounded avatar showing a category's icon or emoji with guaranteed contrast in Light/Dark/AMOLED.
 */
@Composable
fun CategoryAvatar(
    colorHex: String?,
    iconKey: String?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    circular: Boolean = true
) {
    val dark = isAppInDarkTheme()
    val containerColor = remember(colorHex, dark) {
        CategoryColorPalette.adaptiveContainerColor(colorHex, dark)
    }
    val contentColor = remember(colorHex, dark) {
        CategoryColorPalette.adaptiveContentColor(colorHex, dark)
    }
    val shape = if (circular) CircleShape else RoundedCornerShape((size.value * 0.32f).dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        CategoryIcon(
            iconKey = iconKey,
            tint = contentColor,
            size = iconSize
        )
    }
}

/**
 * Expressive compact category badge pill for task/note cards and headers.
 */
@Composable
fun CategoryBadgePill(
    name: String,
    colorHex: String?,
    iconKey: String?,
    modifier: Modifier = Modifier
) {
    val dark = isAppInDarkTheme()
    val containerColor = remember(colorHex, dark) {
        CategoryColorPalette.adaptiveContainerColor(colorHex, dark)
    }
    val contentColor = remember(colorHex, dark) {
        CategoryColorPalette.adaptiveContentColor(colorHex, dark)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CategoryIcon(
                iconKey = iconKey,
                tint = contentColor,
                size = 12.dp
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
