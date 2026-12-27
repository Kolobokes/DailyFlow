package com.dailyflow.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CompletedColor
import com.dailyflow.app.ui.theme.OverdueColor
import com.dailyflow.app.util.MonthCalendarHelper
import com.dailyflow.app.util.MonthDaySummary
import com.dailyflow.app.util.SubtasksHelper
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class MonthAgendaTab { ALL, TASKS, NOTES }

@Composable
fun MonthCalendarView(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    currentDateTime: LocalDateTime,
    monthTasks: List<Task>,
    monthNotes: List<Note>,
    selectedDayTasks: List<Task>,
    selectedDayNotes: List<Note>,
    categories: List<Category>,
    locale: Locale,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenDayTimeline: (LocalDate) -> Unit,
    onTaskClick: (Task) -> Unit,
    onTaskToggle: (Task, Boolean) -> Unit,
    onTaskDelete: (Task) -> Unit,
    onTaskCancel: (Task) -> Unit,
    onTaskFocus: (Task) -> Unit,
    onTaskPostponeTomorrow: (Task) -> Unit,
    onNoteClick: (Note) -> Unit,
    onAddForSelectedDate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val hasBg = LocalHasActiveBackground.current
    val isDark = isAppInDarkTheme()

    var agendaTab by remember { mutableStateOf(MonthAgendaTab.ALL) }

    val categoriesMap = remember(categories) { categories.associateBy { it.id } }
    val gridCells = remember(visibleMonth) { MonthCalendarHelper.buildMonthGridDates(visibleMonth) }
    val weekRows = remember(gridCells) { gridCells.chunked(7) }
    val daySummaries = remember(monthTasks, monthNotes, categoriesMap, visibleMonth, currentDateTime) {
        MonthCalendarHelper.summarizeMonth(
            tasks = monthTasks,
            notes = monthNotes,
            categoriesById = categoriesMap,
            yearMonth = visibleMonth,
            now = currentDateTime
        )
    }

    val totalMonthTasks = remember(daySummaries) { daySummaries.values.sumOf { it.totalTaskCount } }
    val totalMonthNotes = remember(daySummaries) { daySummaries.values.sumOf { it.noteCount } }

    val monthTitle = remember(visibleMonth, locale) {
        val monthName = visibleMonth.month
            .getDisplayName(TextStyle.FULL_STANDALONE, locale)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        "$monthName ${visibleMonth.year}"
    }
    val selectedDayLabel = remember(selectedDate, locale) {
        val formatter = DateTimeFormatter.ofPattern("d MMMM, EEE", locale)
        selectedDate.format(formatter)
    }
    val weekdayLabels = remember(locale) {
        listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
        ).map { it.getDisplayName(TextStyle.SHORT, locale) }
    }

    val visibleTasks = if (agendaTab == MonthAgendaTab.NOTES) emptyList() else selectedDayTasks
    val visibleNotes = if (agendaTab == MonthAgendaTab.TASKS) emptyList() else selectedDayNotes

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp)
    ) {
        // 1. Expressive Month Grid Card
        item(key = "month_grid_card") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (hasBg) 0.90f else 1f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPreviousMonth()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.month_calendar_prev),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = monthTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.month_calendar_summary, totalMonthTasks, totalMonthNotes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNextMonth()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.month_calendar_next),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Weekday header
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdayLabels.forEachIndexed { idx, label ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (idx >= 5) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    // Day rows
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        weekRows.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                week.forEach { date ->
                                    if (date == null) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                        )
                                    } else {
                                        MonthDayCell(
                                            date = date,
                                            isSelected = date == selectedDate,
                                            isToday = date == today,
                                            summary = daySummaries[date],
                                            isDark = isDark,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectDate(date)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Selected Day Header & Open Timeline CTA
        item(key = "selected_day_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedDayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { onOpenDayTimeline(selectedDate) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.month_calendar_open_day),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                val totalSelectedCount = selectedDayTasks.size + selectedDayNotes.size
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "tab_all") {
                        FilterChip(
                            selected = agendaTab == MonthAgendaTab.ALL,
                            onClick = { agendaTab = MonthAgendaTab.ALL },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.month_calendar_filter_all, totalSelectedCount)) }
                        )
                    }
                    item(key = "tab_tasks") {
                        FilterChip(
                            selected = agendaTab == MonthAgendaTab.TASKS,
                            onClick = { agendaTab = MonthAgendaTab.TASKS },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.month_calendar_filter_tasks, selectedDayTasks.size)) }
                        )
                    }
                    item(key = "tab_notes") {
                        FilterChip(
                            selected = agendaTab == MonthAgendaTab.NOTES,
                            onClick = { agendaTab = MonthAgendaTab.NOTES },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.month_calendar_filter_notes, selectedDayNotes.size)) }
                        )
                    }
                }
            }
        }

        // 3. Selected Day Tasks & Notes
        if (visibleTasks.isEmpty() && visibleNotes.isEmpty()) {
            item(key = "empty_day_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (hasBg) 0.88f else 1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(R.string.month_calendar_empty_day),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onAddForSelectedDate,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.month_calendar_add_on_day))
                        }
                    }
                }
            }
        } else {
            if (visibleTasks.isNotEmpty()) {
                items(visibleTasks, key = { "month_task_${it.id}" }) { task ->
                    SwipeableTaskCard(
                        task = task,
                        category = categoriesMap[task.categoryId],
                        onClick = { onTaskClick(task) },
                        onToggle = { isCompleted -> onTaskToggle(task, isCompleted) },
                        onDelete = { onTaskDelete(task) },
                        onCancel = { onTaskCancel(task) },
                        onFocusClick = { onTaskFocus(task) },
                        onPostponeTomorrow = { onTaskPostponeTomorrow(task) }
                    )
                }
            }

            if (visibleNotes.isNotEmpty()) {
                items(visibleNotes, key = { "month_note_${it.id}" }) { note ->
                    MonthAgendaNoteCard(
                        note = note,
                        category = categoriesMap[note.categoryId],
                        isDark = isDark,
                        hasBg = hasBg,
                        onClick = { onNoteClick(note) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    summary: MonthDaySummary?,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        summary?.hasOverdue == true -> OverdueColor.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.primary
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY ->
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.3.dp, borderColor, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )

        if (summary != null && summary.hasAnyItems) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.totalTaskCount > 0) {
                    val allDone = summary.activeTaskCount == 0 && summary.completedTaskCount > 0
                    val dotColors = when {
                        allDone -> listOf(CompletedColor)
                        summary.taskCategoryColors.isNotEmpty() -> summary.taskCategoryColors.map { hex ->
                            if (hex != null) CategoryColorPalette.adaptiveContentColor(hex, isDark)
                            else if (summary.hasOverdue) OverdueColor else MaterialTheme.colorScheme.primary
                        }
                        else -> listOf(if (summary.hasOverdue) OverdueColor else MaterialTheme.colorScheme.primary)
                    }
                    dotColors.take(3).forEach { dotColor ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
                if (summary.noteCount > 0) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.tertiary)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}

@Composable
private fun MonthAgendaNoteCard(
    note: Note,
    category: Category?,
    isDark: Boolean,
    hasBg: Boolean,
    onClick: () -> Unit
) {
    val accent = category?.color?.let { CategoryColorPalette.adaptiveContentColor(it, isDark) }
        ?: MaterialTheme.colorScheme.tertiary
    val cardBg = category?.color?.let { CategoryColorPalette.adaptiveContainerColor(it, isDark) }
        ?: MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (hasBg) 0.88f else 1f)
    val checklistProgress = remember(note.isChecklist, note.checklistItems) {
        if (note.isChecklist) SubtasksHelper.progress(note.checklistItems) else SubtasksHelper.progress(emptyList())
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (note.isChecklist) Icons.Default.Checklist else Icons.Default.Description,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (note.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = note.title.ifBlank { stringResource(R.string.note_title_placeholder) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (note.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val snippet = when {
                    note.isChecklist && checklistProgress.hasItems ->
                        stringResource(R.string.task_detail_subtasks_progress, checklistProgress.completed, checklistProgress.total)
                    note.content.isNotBlank() -> note.content.trim().replace("\n", " ")
                    else -> category?.name.orEmpty()
                }
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
