package com.dailyflow.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailyflow.app.R
import com.dailyflow.app.data.model.*
import com.dailyflow.app.ui.theme.*
import com.dailyflow.app.util.SubtasksHelper
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableTaskCard(
    task: Task,
    category: Category?,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusClick: (() -> Unit)? = null,
    isTimelineCompact: Boolean = false
) {
    val haptics = LocalHapticFeedback.current

    key("${task.id}_${task.status}") {
        val isCompleted = task.status == TaskStatus.COMPLETED
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        if (!isCompleted) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(true)
                        }
                        false
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (isCompleted) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(false)
                        }
                        false
                    }
                    SwipeToDismissBoxValue.Settled -> false
                }
            },
            positionalThreshold = { totalDistance -> totalDistance * 0.3f }
        )

        SwipeToDismissBox(
            state = dismissState,
            modifier = modifier.clip(RoundedCornerShape(18.dp)),
            enableDismissFromStartToEnd = !isCompleted,
            enableDismissFromEndToStart = isCompleted,
            backgroundContent = {
                val direction = dismissState.dismissDirection
                val targetColor = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> CompletedColor.copy(alpha = 0.85f)
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                }
                val bgColor by animateColorAsState(targetValue = targetColor, label = "swipe_bg")
                val alignment = if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Alignment.CenterEnd
                } else {
                    Alignment.CenterStart
                }
                val icon = if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Icons.AutoMirrored.Filled.Undo
                } else {
                    Icons.Default.Check
                }
                val label = if (direction == SwipeToDismissBoxValue.EndToStart) {
                    stringResource(R.string.task_status_pending)
                } else {
                    stringResource(R.string.task_status_completed)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    contentAlignment = alignment
                ) {
                    if (direction != SwipeToDismissBoxValue.Settled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = label, tint = Color.White)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            },
            content = {
                TaskCard(
                    task = task,
                    category = category,
                    onClick = onClick,
                    onToggle = onToggle,
                    onDelete = onDelete,
                    onCancel = onCancel,
                    onFocusClick = onFocusClick,
                    isTimelineCompact = isTimelineCompact,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}

@Composable
fun TaskCard(
    task: Task,
    category: Category?,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusClick: (() -> Unit)? = null,
    isTimelineCompact: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val isCompleted = task.status == TaskStatus.COMPLETED
    val isCancelled = task.status == TaskStatus.CANCELLED
    val isOverdue = task.endDateTime?.isBefore(LocalDateTime.now()) == true && task.status == TaskStatus.PENDING

    val dark = isAppInDarkTheme()
    val parsedCategoryColor = remember(category?.color) {
        category?.color?.let { CategoryColorPalette.parseColor(it) }
    }
    val readableCategoryColor = remember(category?.color, dark) {
        category?.color?.let { CategoryColorPalette.adaptiveContentColor(it, dark) }
    }
    val accentColor = when (task.status) {
        TaskStatus.COMPLETED -> CompletedColor
        TaskStatus.CANCELLED -> CancelledColor
        TaskStatus.PENDING -> parsedCategoryColor ?: MaterialTheme.colorScheme.primary
    }

    val containerColor = when (task.status) {
        TaskStatus.COMPLETED -> CompletedColor.copy(alpha = 0.11f)
        TaskStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
        TaskStatus.PENDING -> category?.color?.let { CategoryColorPalette.adaptiveContainerColor(it, dark) }
            ?: MaterialTheme.colorScheme.surfaceContainerLowest
    }

    val borderColor = when {
        isOverdue -> OverdueColor.copy(alpha = 0.45f)
        task.status == TaskStatus.PENDING -> accentColor.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    val checkScale by animateFloatAsState(
        targetValue = if (isCompleted) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_scale"
    )

    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val timeText = remember(task.startDateTime, task.endDateTime) {
        if (task.startDateTime != null && task.endDateTime != null) {
            "${task.startDateTime.format(timeFormatter)}–${task.endDateTime.format(timeFormatter)}"
        } else {
            task.startDateTime?.format(timeFormatter) ?: ""
        }
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (task.status == TaskStatus.PENDING) 1.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 10.dp,
                    end = 6.dp,
                    top = if (isTimelineCompact) 6.dp else 10.dp,
                    bottom = if (isTimelineCompact) 6.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Expressive left color accent pill
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (isTimelineCompact) 28.dp else 40.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Main content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isTimelineCompact) 2.dp else 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (task.priority == Priority.HIGH && task.status == TaskStatus.PENDING) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(HighPriorityColor)
                        )
                    }
                    Text(
                        text = task.title,
                        style = if (isTimelineCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (isTimelineCompact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (isCompleted || isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (isCompleted || isCancelled) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                // Optional 1-line description snippet (outside compact timeline blocks)
                if (!isTimelineCompact && !task.description.isNullOrBlank()) {
                    Text(
                        text = task.description.trim().replace("\n", " "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val subtaskProgress = remember(task.subtasks) { SubtasksHelper.progress(task.subtasks) }
                val hasReminder = task.reminderEnabled
                val hasRecurrence = !task.seriesId.isNullOrBlank()
                val hasAttachment = !task.attachedFileUri.isNullOrBlank()
                val hasCalendar = task.externalCalendarEventId != null || task.externalCalendarId != null

                if (!isTimelineCompact || timeText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                style = TabularTimeTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isOverdue) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = OverdueColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (!isTimelineCompact && category != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                CategoryIcon(
                                    iconKey = category.icon,
                                    tint = readableCategoryColor ?: MaterialTheme.colorScheme.primary,
                                    size = 13.dp
                                )
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = readableCategoryColor ?: MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!isTimelineCompact) {
                            if (subtaskProgress.hasItems) {
                                val allSubtasksDone = subtaskProgress.completed == subtaskProgress.total
                                val subTint = if (allSubtasksDone) CompletedColor else MaterialTheme.colorScheme.onSurfaceVariant
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Checklist,
                                        contentDescription = null,
                                        tint = subTint,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${subtaskProgress.completed}/${subtaskProgress.total}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subTint
                                    )
                                }
                            }
                            if (hasReminder) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (hasRecurrence) {
                                Icon(
                                    imageVector = Icons.Default.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (hasAttachment) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (hasCalendar) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                if (!isTimelineCompact && subtaskProgress.hasItems) {
                    LinearProgressIndicator(
                        progress = { subtaskProgress.fraction },
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (subtaskProgress.completed == subtaskProgress.total) CompletedColor else accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
                if (!isTimelineCompact && task.tags.isNotEmpty()) {
                    TagPillsRow(
                        tags = task.tags,
                        maxVisible = 3,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            // Optional Focus quick-launch button for active/pending tasks
            if (onFocusClick != null && task.status == TaskStatus.PENDING && !isTimelineCompact) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFocusClick()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.home_focus_action),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Spring-animated completion checkbox
            Box(
                modifier = Modifier
                    .scale(checkScale)
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isCompleted) CompletedColor else Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = if (isCompleted) CompletedColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle(!isCompleted)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Overflow actions menu
            var showMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (onFocusClick != null && task.status == TaskStatus.PENDING) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_focus_action)) },
                            onClick = {
                                showMenu = false
                                onFocusClick()
                            },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isCompleted) stringResource(R.string.task_return_to_pending)
                                else stringResource(R.string.task_mark_done)
                            )
                        },
                        onClick = {
                            onToggle(!isCompleted)
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                if (isCompleted) Icons.AutoMirrored.Filled.Undo else Icons.Default.Check,
                                contentDescription = null
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cancel)) },
                        onClick = {
                            onCancel()
                            showMenu = false
                        },
                        leadingIcon = { Icon(Icons.Default.Cancel, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            onDelete()
                            showMenu = false
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                    )
                }
            }
        }
    }
}


