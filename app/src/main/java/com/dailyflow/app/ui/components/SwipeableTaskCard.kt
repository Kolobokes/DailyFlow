package com.dailyflow.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.graphics.Color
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
    onPostponeTomorrow: (() -> Unit)? = null,
    onPostponeToday: (() -> Unit)? = null,
    isTimelineCompact: Boolean = false
) {
    val haptics = LocalHapticFeedback.current

    key("${task.id}_${task.status}_${task.startDateTime}") {
        val isPending = task.status == TaskStatus.PENDING
        val isCompleted = task.status == TaskStatus.COMPLETED
        val isCancelled = task.status == TaskStatus.CANCELLED
        val canSwipeLeftTomorrow = isPending && onPostponeTomorrow != null

        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        if (isPending) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(true)
                        } else if (isCancelled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(false)
                        }
                        false
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (isCompleted) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(false)
                        } else if (canSwipeLeftTomorrow) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPostponeTomorrow?.invoke()
                        }
                        false
                    }
                    SwipeToDismissBoxValue.Settled -> false
                }
            },
            positionalThreshold = { totalDistance -> totalDistance * 0.28f }
        )

        SwipeToDismissBox(
            state = dismissState,
            modifier = modifier.clip(RoundedCornerShape(18.dp)),
            enableDismissFromStartToEnd = isPending || isCancelled,
            enableDismissFromEndToStart = isCompleted || canSwipeLeftTomorrow,
            backgroundContent = {
                val direction = dismissState.dismissDirection
                val targetColor = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> if (isCancelled) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                    } else {
                        CompletedColor.copy(alpha = 0.88f)
                    }
                    SwipeToDismissBoxValue.EndToStart -> if (isCompleted) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    }
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                }
                val bgColor by animateColorAsState(targetValue = targetColor, label = "swipe_bg")
                val alignment = if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Alignment.CenterEnd
                } else {
                    Alignment.CenterStart
                }
                val icon = when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> if (isCompleted) {
                        Icons.AutoMirrored.Filled.Undo
                    } else {
                        Icons.Default.EventRepeat
                    }
                    SwipeToDismissBoxValue.StartToEnd -> if (isCancelled) {
                        Icons.AutoMirrored.Filled.Undo
                    } else {
                        Icons.Default.Check
                    }
                    SwipeToDismissBoxValue.Settled -> Icons.Default.Check
                }
                val label = when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> if (isCompleted) {
                        stringResource(R.string.task_return_to_pending)
                    } else {
                        stringResource(R.string.task_action_tomorrow)
                    }
                    SwipeToDismissBoxValue.StartToEnd -> if (isCancelled) {
                        stringResource(R.string.task_return_to_pending)
                    } else {
                        stringResource(R.string.task_status_completed)
                    }
                    SwipeToDismissBoxValue.Settled -> ""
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
                                fontWeight = FontWeight.SemiBold,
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
                    onPostponeTomorrow = onPostponeTomorrow,
                    onPostponeToday = onPostponeToday,
                    isTimelineCompact = isTimelineCompact,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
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
    onPostponeTomorrow: (() -> Unit)? = null,
    onPostponeToday: (() -> Unit)? = null,
    isTimelineCompact: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val isPending = task.status == TaskStatus.PENDING
    val isCompleted = task.status == TaskStatus.COMPLETED
    val isCancelled = task.status == TaskStatus.CANCELLED
    val isOverdue = task.endDateTime?.isBefore(LocalDateTime.now()) == true && isPending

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
        isPending -> accentColor.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val timeText = remember(task.startDateTime, task.endDateTime) {
        if (task.startDateTime != null && task.endDateTime != null) {
            "${task.startDateTime.format(timeFormatter)}–${task.endDateTime.format(timeFormatter)}"
        } else {
            task.startDateTime?.format(timeFormatter) ?: ""
        }
    }

    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showMenu = true
                }
            ),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (isPending) 1.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 10.dp,
                    end = 4.dp,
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

            // Main content (gains ~66dp horizontal room after removing inline play & checkbox)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isTimelineCompact) 2.dp else 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when {
                        isCompleted -> {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = stringResource(R.string.task_status_completed),
                                tint = CompletedColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        isCancelled -> {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = stringResource(R.string.task_status_cancelled),
                                tint = CancelledColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        task.priority == Priority.HIGH -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(HighPriorityColor)
                            )
                        }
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

            // Single clean overflow entry point (long-press also opens modern action sheet)
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.menu),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showMenu) {
        val subtitleText = listOfNotNull(
            timeText.ifBlank { null },
            category?.name
        ).joinToString(" · ").ifBlank { null }

        val quickActions = buildList {
            if (isPending && onPostponeToday != null) {
                add(
                    ModernQuickAction(
                        label = stringResource(R.string.task_action_today),
                        icon = Icons.Default.Today,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onPostponeToday
                    )
                )
            } else if (isPending && onFocusClick != null) {
                add(
                    ModernQuickAction(
                        label = stringResource(R.string.home_focus_action),
                        icon = Icons.Default.PlayArrow,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onFocusClick
                    )
                )
            }
            if (isPending && onPostponeTomorrow != null) {
                add(
                    ModernQuickAction(
                        label = stringResource(R.string.task_action_tomorrow),
                        icon = Icons.Default.EventRepeat,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onPostponeTomorrow
                    )
                )
            }
            add(
                ModernQuickAction(
                    label = if (isCompleted || isCancelled) {
                        stringResource(R.string.task_detail_status_chip_pending)
                    } else {
                        stringResource(R.string.task_detail_status_chip_completed)
                    },
                    icon = if (isCompleted || isCancelled) Icons.AutoMirrored.Filled.Undo else Icons.Default.Check,
                    containerColor = if (isCompleted || isCancelled) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        CompletedColor.copy(alpha = 0.18f)
                    },
                    contentColor = if (isCompleted || isCancelled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        CompletedColor
                    },
                    onClick = { onToggle(!isCompleted && !isCancelled) }
                )
            )
        }

        val secondaryActions = buildList {
            if (isPending && onPostponeToday != null && onFocusClick != null) {
                add(
                    ModernSheetAction(
                        label = stringResource(R.string.home_focus_action),
                        icon = Icons.Default.PlayArrow,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onFocusClick
                    )
                )
            }
            if (!isCancelled) {
                add(
                    ModernSheetAction(
                        label = stringResource(R.string.cancel),
                        icon = Icons.Default.Cancel,
                        onClick = onCancel
                    )
                )
            }
        }

        ModernActionSheet(
            title = task.title,
            subtitle = subtitleText,
            leadingBadge = category?.let { cat ->
                {
                    CategoryAvatar(
                        colorHex = cat.color,
                        iconKey = cat.icon,
                        size = 38.dp,
                        iconSize = 20.dp
                    )
                }
            },
            quickActions = quickActions,
            actions = secondaryActions,
            destructiveAction = ModernSheetAction(
                label = stringResource(R.string.delete),
                icon = Icons.Default.DeleteOutline,
                onClick = onDelete
            ),
            onDismiss = { showMenu = false }
        )
    }
}
