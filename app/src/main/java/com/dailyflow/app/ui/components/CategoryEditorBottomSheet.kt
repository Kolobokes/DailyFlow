package com.dailyflow.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyflow.app.R
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CategoryIconGroup
import com.dailyflow.app.ui.theme.CategoryIconRegistry
import com.dailyflow.app.ui.theme.CategoryVisualMath

data class CategoryDraft(
    val id: String? = null,
    val name: String,
    val color: String,
    val icon: String,
    val forTasks: Boolean = true,
    val forNotes: Boolean = true,
    val defaultCalendarId: Long? = null,
    val defaultDurationMinutes: Int? = null,
    val keywords: String? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorBottomSheet(
    category: Category? = null,
    defaultForTasks: Boolean = true,
    defaultForNotes: Boolean = true,
    writableCalendars: List<DeviceCalendar> = emptyList(),
    showSmartDefaults: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (CategoryDraft) -> Unit,
    onArchive: ((String) -> Unit)? = null,
    onUnarchive: ((String) -> Unit)? = null,
    onRequestDelete: ((Category) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val isDark = isAppInDarkTheme()

    var name by remember(category) { mutableStateOf(category?.name ?: "") }
    var selectedColor by remember(category) {
        mutableStateOf(category?.color ?: CategoryColorPalette.colors.first())
    }
    var selectedIcon by remember(category) { mutableStateOf(category?.icon ?: "work") }
    var forTasks by remember(category) { mutableStateOf(category?.forTasks ?: defaultForTasks) }
    var forNotes by remember(category) { mutableStateOf(category?.forNotes ?: defaultForNotes) }
    var defaultDurationMinutes by remember(category) { mutableStateOf(category?.defaultDurationMinutes) }
    var defaultCalendarId by remember(category) { mutableStateOf(category?.defaultCalendarId) }
    var keywordsText by remember(category) { mutableStateOf(category?.keywords ?: "") }
    var iconTabIndex by remember(category) {
        mutableStateOf(if (CategoryVisualMath.isEmojiKey(category?.icon)) 1 else 0)
    }
    var iconSearchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<CategoryIconGroup?>(null) }
    var customEmojiText by remember(category) {
        mutableStateOf(CategoryVisualMath.extractEmoji(category?.icon) ?: "")
    }
    var showNameError by remember { mutableStateOf(false) }

    val filteredIcons = remember(iconSearchQuery, selectedGroup) {
        CategoryIconRegistry.searchIcons(iconSearchQuery, selectedGroup)
    }

    val previewAccent = remember(selectedColor) { CategoryColorPalette.parseColor(selectedColor) }
    val previewContainer = remember(selectedColor, isDark) {
        CategoryColorPalette.adaptiveContainerColor(selectedColor, isDark)
    }
    val previewName = name.trim().ifBlank { stringResource(R.string.category_preview_placeholder) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (category == null) stringResource(R.string.new_category)
                    else stringResource(R.string.edit_category),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (category != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (category.isArchived && onUnarchive != null) {
                            IconButton(onClick = { onUnarchive(category.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Unarchive,
                                    contentDescription = stringResource(R.string.unarchive_category)
                                )
                            }
                        } else if (!category.isArchived && onArchive != null) {
                            IconButton(onClick = { onArchive(category.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = stringResource(R.string.archive_category)
                                )
                            }
                        }
                        if (onRequestDelete != null) {
                            IconButton(onClick = { onRequestDelete(category) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable form body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live M3E Preview Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = previewContainer,
                    border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(previewAccent)
                        )
                        CategoryAvatar(
                            colorHex = selectedColor,
                            iconKey = selectedIcon,
                            size = 38.dp,
                            iconSize = 19.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.category_preview_task_sample),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CategoryBadgePill(
                                name = previewName,
                                colorHex = selectedColor,
                                iconKey = selectedIcon
                            )
                        }
                    }
                }

                // Category Name
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (showNameError && it.isNotBlank()) showNameError = false
                    },
                    label = { Text(stringResource(R.string.category_name)) },
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text(stringResource(R.string.category_name_required)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    trailingIcon = {
                        if (name.isNotEmpty()) {
                            IconButton(onClick = { name = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Scope chips (Tasks / Notes)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.category_scope_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = forTasks,
                            onClick = {
                                if (forTasks && !forNotes) return@FilterChip
                                forTasks = !forTasks
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.category_for_tasks)) }
                        )
                        FilterChip(
                            selected = forNotes,
                            onClick = {
                                if (forNotes && !forTasks) return@FilterChip
                                forNotes = !forNotes
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.category_for_notes)) }
                        )
                    }
                }

                // Color Palette
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.category_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        CategoryColorPalette.colors.forEach { hex ->
                            val isSelected = selectedColor.equals(hex, ignoreCase = true)
                            val color = remember(hex) { CategoryColorPalette.parseColor(hex) }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedColor = hex
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Icons / Emoji Switcher
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = iconTabIndex == 0,
                            onClick = { iconTabIndex = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            label = { Text(stringResource(R.string.category_icons_tab)) }
                        )
                        SegmentedButton(
                            selected = iconTabIndex == 1,
                            onClick = { iconTabIndex = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            label = { Text(stringResource(R.string.category_emoji_tab)) }
                        )
                    }

                    if (iconTabIndex == 0) {
                        OutlinedTextField(
                            value = iconSearchQuery,
                            onValueChange = { iconSearchQuery = it },
                            placeholder = { Text(stringResource(R.string.category_icon_search_hint)) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (iconSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { iconSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGroup == null,
                                    onClick = { selectedGroup = null },
                                    shape = RoundedCornerShape(10.dp),
                                    label = { Text(stringResource(R.string.filter_categories_all)) }
                                )
                            }
                            items(CategoryIconGroup.values().toList()) { group ->
                                FilterChip(
                                    selected = selectedGroup == group,
                                    onClick = { selectedGroup = if (selectedGroup == group) null else group },
                                    shape = RoundedCornerShape(10.dp),
                                    label = { Text(stringResource(group.labelRes())) }
                                )
                            }
                        }

                        if (filteredIcons.isEmpty()) {
                            Text(
                                text = stringResource(R.string.category_icon_no_results),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filteredIcons.forEach { item ->
                                    val isSelected = selectedIcon == item.key
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) previewContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 0.dp,
                                                color = if (isSelected) previewAccent else Color.Transparent,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedIcon = item.key
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.vector,
                                            contentDescription = item.key,
                                            tint = if (isSelected) {
                                                CategoryColorPalette.adaptiveContentColor(selectedColor, isDark)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = customEmojiText,
                            onValueChange = { value ->
                                val trimmed = value.trim()
                                customEmojiText = trimmed.take(4)
                                if (trimmed.isNotEmpty()) {
                                    selectedIcon = CategoryVisualMath.encodeEmoji(customEmojiText)
                                }
                            },
                            placeholder = { Text(stringResource(R.string.category_emoji_custom_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CategoryIconRegistry.curatedEmojis.forEach { emoji ->
                                val encoded = CategoryVisualMath.encodeEmoji(emoji)
                                val isSelected = selectedIcon == encoded
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) previewContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                                        )
                                        .border(
                                            width = if (isSelected) 2.dp else 0.dp,
                                            color = if (isSelected) previewAccent else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedIcon = encoded
                                            customEmojiText = emoji
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }

                // Smart Context Defaults (Duration, Google Calendar, Auto-match Keywords)
                if (showSmartDefaults) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.category_smart_defaults_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (forTasks) {
                                // Default Duration chips
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.category_default_duration_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val durationOptions = listOf(
                                        null to R.string.category_default_none,
                                        15 to R.string.category_duration_15m,
                                        30 to R.string.quick_add_duration_30m,
                                        45 to R.string.category_duration_45m,
                                        60 to R.string.quick_add_duration_1h,
                                        90 to R.string.quick_add_duration_90m,
                                        120 to R.string.quick_add_duration_2h
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(durationOptions) { (mins, labelRes) ->
                                            FilterChip(
                                                selected = defaultDurationMinutes == mins,
                                                onClick = { defaultDurationMinutes = mins },
                                                shape = RoundedCornerShape(10.dp),
                                                label = { Text(stringResource(labelRes)) }
                                            )
                                        }
                                    }
                                }

                                // Default Google Calendar chips (when calendars are available)
                                if (writableCalendars.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = stringResource(R.string.category_default_calendar_label),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item {
                                                FilterChip(
                                                    selected = defaultCalendarId == null,
                                                    onClick = { defaultCalendarId = null },
                                                    shape = RoundedCornerShape(10.dp),
                                                    label = { Text(stringResource(R.string.category_default_calendar_inherit)) }
                                                )
                                            }
                                            items(writableCalendars, key = { it.id }) { cal ->
                                                FilterChip(
                                                    selected = defaultCalendarId == cal.id,
                                                    onClick = {
                                                        defaultCalendarId = if (defaultCalendarId == cal.id) null else cal.id
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    leadingIcon = {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(9.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(cal.color))
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = cal.displayName,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Auto-match keywords
                            OutlinedTextField(
                                value = keywordsText,
                                onValueChange = { keywordsText = it },
                                label = { Text(stringResource(R.string.category_keywords_label)) },
                                placeholder = { Text(stringResource(R.string.category_keywords_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Sticky bottom action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            showNameError = true
                            return@Button
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(
                            CategoryDraft(
                                id = category?.id,
                                name = trimmed,
                                color = selectedColor,
                                icon = selectedIcon,
                                forTasks = forTasks,
                                forNotes = forNotes,
                                defaultCalendarId = if (forTasks) defaultCalendarId else null,
                                defaultDurationMinutes = if (forTasks) defaultDurationMinutes else null,
                                keywords = keywordsText.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (category == null) stringResource(R.string.quick_add_create)
                        else stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun CategoryIconGroup.labelRes(): Int = when (this) {
    CategoryIconGroup.WORK -> R.string.category_icon_group_work
    CategoryIconGroup.LIFE -> R.string.category_icon_group_life
    CategoryIconGroup.HEALTH -> R.string.category_icon_group_health
    CategoryIconGroup.FINANCE -> R.string.category_icon_group_finance
    CategoryIconGroup.CREATIVE -> R.string.category_icon_group_creative
    CategoryIconGroup.TRAVEL -> R.string.category_icon_group_travel
    CategoryIconGroup.SYMBOLS -> R.string.category_icon_group_symbols
}
