package com.dailyflow.app.ui.screen

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.focus.FocusSessionState
import com.dailyflow.app.focus.FocusStatus
import com.dailyflow.app.ui.components.QuickAddBottomSheet
import com.dailyflow.app.ui.components.SwipeableTaskCard
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.TabularTimeTextStyle
import com.dailyflow.app.ui.viewmodel.HomeViewModel
import com.dailyflow.app.ui.viewmodel.RecurringActionDialogState
import com.dailyflow.app.ui.viewmodel.RecurringActionType
import com.dailyflow.app.util.HeroTaskInfo
import com.dailyflow.app.util.ScheduleShiftHelper
import com.himanshoe.kalendar.Kalendar
import com.himanshoe.kalendar.KalendarEvent
import com.himanshoe.kalendar.KalendarEvents
import com.himanshoe.kalendar.KalendarType
import com.himanshoe.kalendar.color.KalendarColors
import com.himanshoe.kalendar.ui.firey.DaySelectionMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    viewModel: HomeViewModel = hiltViewModel(),
    openQuickAddOnStart: Boolean = false,
    onQuickAddOpened: () -> Unit = {}
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val tasks by viewModel.tasksForSelectedDate.collectAsState()
    val weekTaskDates by viewModel.weekTaskDates.collectAsState()
    val notes by viewModel.notesForSelectedDate.collectAsState()
    val overdueTasks by viewModel.overdueTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val dailyProgress by viewModel.dailyProgress.collectAsState()
    val focusState by viewModel.focusState.collectAsState()
    val defaultReminderMinutes by viewModel.defaultReminderMinutes.collectAsState()

    var showCalendar by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showQuickAdd by remember { mutableStateOf(false) }
    var quickAddInitialTime by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var showRecurringActionDialog by remember { mutableStateOf(false) }
    var recurringDialogState by remember { mutableStateOf<RecurringActionDialogState?>(null) }

    val selectedLocalDate = selectedDate.toLocalDate()
    val today = LocalDate.now()
    val isToday = selectedLocalDate == today

    fun nextSuggestedStartTime(): LocalTime {
        return if (isToday) {
            val now = LocalTime.now()
            LocalTime.of((now.hour + 1).coerceAtMost(23), 0)
        } else {
            LocalTime.of(9, 0)
        }
    }

    LaunchedEffect(openQuickAddOnStart) {
        if (openQuickAddOnStart) {
            quickAddInitialTime = nextSuggestedStartTime()
            showQuickAdd = true
            onQuickAddOpened()
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val fileDateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT) }
    var pendingDailyPlanExport by remember { mutableStateOf<String?>(null) }

    val currentDateTime by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(30_000L)
        }
    }

    val currentLocale = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }

    val heroInfo = remember(tasks, currentDateTime, isToday) {
        if (isToday) ScheduleShiftHelper.findHeroTask(tasks, currentDateTime) else null
    }

    val activeTaskCount = remember(tasks) { tasks.count { it.status != TaskStatus.CANCELLED } }
    val completedTaskCount = remember(tasks) { tasks.count { it.status == TaskStatus.COMPLETED } }
    val animatedProgress by animateFloatAsState(
        targetValue = dailyProgress,
        animationSpec = tween(durationMillis = 450),
        label = "day_progress"
    )

    val dailyPlanExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingDailyPlanExport
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(text.toByteArray(StandardCharsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.daily_plan_saved), Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.file_save_error), Toast.LENGTH_SHORT).show()
            }
        }
        pendingDailyPlanExport = null
    }

    LaunchedEffect(Unit) {
        viewModel.recurringActionDialog.collectLatest { state ->
            recurringDialogState = state
            showRecurringActionDialog = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    quickAddInitialTime = nextSuggestedStartTime()
                    showQuickAdd = true
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add), fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            // Expressive Header
            DayHeaderBar(
                selectedDate = selectedLocalDate,
                isToday = isToday,
                progressPercent = (animatedProgress * 100f).roundToInt(),
                completedCount = completedTaskCount,
                totalCount = activeTaskCount,
                showCalendar = showCalendar,
                locale = currentLocale,
                onDateClick = { showDatePicker = true },
                onTodayClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectToday()
                },
                onToggleCalendar = { showCalendar = !showCalendar },
                onExportPlan = {
                    coroutineScope.launch {
                        val exportText = runCatching {
                            viewModel.exportDailyPlan(selectedLocalDate)
                        }.onFailure {
                            Toast.makeText(context, context.getString(R.string.file_save_error), Toast.LENGTH_SHORT).show()
                        }.getOrNull() ?: return@launch
                        pendingDailyPlanExport = exportText
                        val fileName = "plan_${selectedLocalDate.format(fileDateFormatter)}.txt"
                        dailyPlanExportLauncher.launch(fileName)
                    }
                }
            )

            // Interactive Week Strip
            WeekStripBar(
                selectedDate = selectedLocalDate,
                today = today,
                datesWithTasks = weekTaskDates,
                locale = currentLocale,
                onSelectDate = { date ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.updateSelectedDate(date.atStartOfDay())
                },
                onPreviousWeek = { viewModel.selectPreviousWeek() },
                onNextWeek = { viewModel.selectNextWeek() }
            )

            // Collapsible full month calendar
            AnimatedVisibility(
                visible = showCalendar,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    val dayNames = remember(currentLocale) {
                        DayOfWeek.values().map { it.getDisplayName(TextStyle.SHORT, currentLocale) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayNames.forEachIndexed { index, label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (index >= 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Kalendar(
                        currentDay = selectedLocalDate.toKotlinLocalDate(),
                        kalendarType = KalendarType.Firey,
                        showLabel = false,
                        events = KalendarEvents(
                            events = tasks.mapNotNull { task ->
                                task.startDateTime?.toLocalDate()?.let { startDate ->
                                    KalendarEvent(
                                        date = startDate.toKotlinLocalDate(),
                                        eventName = task.title
                                    )
                                }
                            }
                        ),
                        kalendarColors = KalendarColors.default(),
                        daySelectionMode = DaySelectionMode.Single,
                        onDayClick = { date, _ ->
                            viewModel.updateSelectedDate(date.toJavaLocalDate().atStartOfDay())
                            showCalendar = false
                        },
                        headerContent = { monthName, year ->
                            val monthKey = monthName.name
                            val parsedMonth = runCatching {
                                java.time.Month.valueOf(monthKey.uppercase(Locale.ROOT))
                            }.getOrNull()
                            val displayMonth = parsedMonth?.getDisplayName(TextStyle.FULL, currentLocale)
                                ?.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(currentLocale) else ch.toString() }
                                ?: monthKey
                            Text(
                                text = "$displayMonth $year",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    )
                }
            }

            // Active Focus Session Banner (visible when timer is running/paused in background)
            AnimatedVisibility(
                visible = focusState.isActiveSession,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ActiveFocusBanner(
                    state = focusState,
                    onClick = {
                        navController.navigate(Screen.Focus.createRoute(focusState.taskId))
                    },
                    onTogglePlayPause = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleFocusPlayPause()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Hero "Now / Up Next" Card (Material 3 Expressive focal point)
            if (heroInfo != null) {
                HeroNowCard(
                    heroInfo = heroInfo,
                    category = categories.find { it.id == heroInfo.task.categoryId },
                    onCardClick = {
                        navController.navigate(Screen.TaskDetail.createRoute(heroInfo.task.id, null))
                    },
                    onFocusClick = {
                        navController.navigate(Screen.Focus.createRoute(heroInfo.task.id))
                    },
                    onShift15Min = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        coroutineScope.launch {
                            val count = viewModel.shiftScheduleFromTask(heroInfo.task.id, 15L)
                            if (count > 0) {
                                snackbarHostState.showSnackbar(context.getString(R.string.home_shift_done, count))
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            } else if (activeTaskCount > 0) {
                DayProgressPill(
                    progress = animatedProgress,
                    completedCount = completedTaskCount,
                    totalCount = activeTaskCount,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Compact tonal badges for overdue tasks and day notes
            if (overdueTasks.isNotEmpty() || notes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (overdueTasks.isNotEmpty()) {
                        Surface(
                            onClick = { navController.navigate(Screen.OverdueTasks.route) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.overdue_count, overdueTasks.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (notes.isNotEmpty()) {
                        Surface(
                            onClick = { navController.navigate(Screen.Notes.createRoute(selectedLocalDate.toString())) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.today_notes_count, notes.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Timeline canvas
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                VerticalTimeline(
                    tasks = tasks,
                    categories = categories,
                    selectedDate = selectedLocalDate,
                    currentDateTime = currentDateTime,
                    onTaskClick = { task ->
                        navController.navigate(Screen.TaskDetail.createRoute(task.id, null))
                    },
                    onToggle = { task, isCompleted ->
                        viewModel.toggleTaskCompletion(task.id, isCompleted)
                    },
                    onDelete = { task -> viewModel.deleteTask(task.id) },
                    onCancel = { task -> viewModel.cancelTask(task.id) },
                    onFocusClick = { task ->
                        navController.navigate(Screen.Focus.createRoute(task.id))
                    },
                    onAddTask = { hour ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        quickAddInitialTime = LocalTime.of(hour, 0)
                        showQuickAdd = true
                    }
                )
            }
        }
    }

    if (showQuickAdd) {
        QuickAddBottomSheet(
            initialDate = selectedLocalDate,
            initialStartTime = quickAddInitialTime,
            categories = categories,
            defaultReminderMinutes = defaultReminderMinutes,
            onDismiss = { showQuickAdd = false },
            onCreateTask = { title, startDt, endDt, categoryId, priority, reminderEnabled, reminderMinutes ->
                viewModel.quickAddTask(
                    title = title,
                    startDateTime = startDt,
                    endDateTime = endDt,
                    categoryId = categoryId,
                    priority = priority,
                    reminderEnabled = reminderEnabled,
                    reminderMinutes = reminderMinutes
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.quick_add_task_created))
                }
            },
            onCreateNote = { title, content, categoryId, dateTime, isChecklist ->
                viewModel.quickAddNote(
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    dateTime = dateTime,
                    isChecklist = isChecklist
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.quick_add_note_created))
                }
            },
            onOpenFullTaskForm = { date, startTime, endTime ->
                navController.navigate(
                    Screen.TaskDetail.createRoute(
                        taskId = null,
                        selectedDate = date.toString(),
                        startTime = startTime.toString(),
                        endTime = endTime.toString()
                    )
                )
            },
            onOpenFullNoteForm = { categoryId ->
                navController.navigate(Screen.NoteDetail.createRoute(null, categoryId))
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedLocalDate
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        )
        val localizedContext = remember(context, currentLocale) {
            val config = Configuration(context.resources.configuration)
            config.setLocale(currentLocale)
            context.createConfigurationContext(config)
        }
        val localizedConfiguration = remember(localizedContext) { localizedContext.resources.configuration }

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val selected = java.time.Instant.ofEpochMilli(it)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toLocalDate()
                        viewModel.updateSelectedDate(selected.atStartOfDay())
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    if (showRecurringActionDialog && recurringDialogState != null) {
        val state = recurringDialogState!!
        val isDelete = state.actionType == RecurringActionType.DELETE
        AlertDialog(
            onDismissRequest = {
                showRecurringActionDialog = false
                viewModel.dismissRecurringActionDialog()
            },
            title = {
                Text(
                    if (isDelete) stringResource(R.string.recurring_action_delete_title)
                    else stringResource(R.string.recurring_action_cancel_title)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.recurring_action_message))
                    TextButton(onClick = {
                        showRecurringActionDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS)
                    }) {
                        Text(stringResource(R.string.recurring_action_this))
                    }
                    TextButton(onClick = {
                        showRecurringActionDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS_AND_FUTURE)
                    }) {
                        Text(stringResource(R.string.recurring_action_future))
                    }
                    TextButton(onClick = {
                        showRecurringActionDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.ENTIRE_SERIES)
                    }) {
                        Text(stringResource(R.string.recurring_action_series))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showRecurringActionDialog = false
                    viewModel.dismissRecurringActionDialog()
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun DayHeaderBar(
    selectedDate: LocalDate,
    isToday: Boolean,
    progressPercent: Int,
    completedCount: Int,
    totalCount: Int,
    showCalendar: Boolean,
    locale: Locale,
    onDateClick: () -> Unit,
    onTodayClick: () -> Unit,
    onToggleCalendar: () -> Unit,
    onExportPlan: () -> Unit
) {
    val dateTitle = remember(selectedDate, locale) {
        selectedDate.format(DateTimeFormatter.ofPattern("d MMMM", locale))
    }
    val dayOfWeek = remember(selectedDate, locale) {
        selectedDate.dayOfWeek
            .getDisplayName(TextStyle.FULL, locale)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onDateClick)
                .padding(vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = dateTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            val subtitle = if (totalCount > 0) {
                "$dayOfWeek · ${stringResource(R.string.home_day_progress_percent, progressPercent)}"
            } else {
                dayOfWeek
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isToday) {
            FilledTonalButton(
                onClick = onTodayClick,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_today_button),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        } else if (totalCount > 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = stringResource(R.string.home_tasks_count_badge, completedCount, totalCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        IconButton(onClick = onToggleCalendar) {
            Icon(
                imageVector = if (showCalendar) Icons.Default.ExpandLess else Icons.Default.CalendarMonth,
                contentDescription = if (showCalendar) stringResource(R.string.collapse_calendar) else stringResource(R.string.expand_calendar),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        var menuExpanded by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.menu),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.export_daily_plan)) },
                    onClick = {
                        menuExpanded = false
                        onExportPlan()
                    },
                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) }
                )
            }
        }
    }
}

@Composable
private fun WeekStripBar(
    selectedDate: LocalDate,
    today: LocalDate,
    datesWithTasks: Set<LocalDate>,
    locale: Locale,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit
) {
    val weekStart = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDays = remember(weekStart) {
        (0L..6L).map { weekStart.plusDays(it) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPreviousWeek,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.previous_day),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weekDays.forEach { day ->
                val isSelected = day == selectedDate
                val isDayToday = day == today
                val hasTasks = day in datesWithTasks
                val dayLabel = remember(day, locale) {
                    day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                        .take(2)
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
                }

                val bgColor = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isDayToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    else -> Color.Transparent
                }
                val textColor = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isDayToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .then(
                            if (isDayToday && !isSelected) {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    RoundedCornerShape(16.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectDate(day) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = if (isSelected) 0.9f else 0.65f)
                    )
                    Text(
                        text = day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected || isDayToday) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !hasTasks -> Color.Transparent
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }
        }

        IconButton(
            onClick = onNextWeek,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.next_day),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ActiveFocusBanner(
    state: FocusSessionState,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = state.status == FocusStatus.RUNNING
    val statusLabel = if (isRunning) {
        stringResource(R.string.focus_active_banner_running, state.formattedRemainingTime)
    } else {
        stringResource(R.string.focus_active_banner_paused, state.formattedRemainingTime)
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusLabel,
                    style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = state.taskTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isRunning) {
                        stringResource(R.string.focus_pause)
                    } else {
                        stringResource(R.string.focus_resume)
                    },
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroNowCard(
    heroInfo: HeroTaskInfo,
    category: Category?,
    onCardClick: () -> Unit,
    onFocusClick: () -> Unit,
    onShift15Min: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val timeRange = remember(heroInfo.task.startDateTime, heroInfo.task.endDateTime) {
        val start = heroInfo.task.startDateTime?.format(timeFormatter) ?: ""
        val end = heroInfo.task.endDateTime?.format(timeFormatter)
        if (end != null) "$start–$end" else start
    }

    val badgeLabel = if (heroInfo.isActiveNow) {
        stringResource(R.string.home_now_badge)
    } else {
        stringResource(R.string.home_next_badge)
    }

    val countdownText = if (heroInfo.isActiveNow) {
        stringResource(R.string.home_remaining_minutes, heroInfo.remainingMinutes.toInt())
    } else {
        val mins = heroInfo.startsInMinutes
        if (mins >= 60) {
            stringResource(R.string.home_starts_in_hours, (mins / 60).toInt(), (mins % 60).toInt())
        } else {
            stringResource(R.string.home_starts_in_minutes, mins.toInt())
        }
    }

    val containerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier
                .background(containerBrush)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$badgeLabel · $timeRange",
                        style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = countdownText,
                        style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = heroInfo.task.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (heroInfo.isActiveNow) {
                LinearProgressIndicator(
                    progress = { heroInfo.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category?.name ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onShift15Min,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.home_shift_15m),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Button(
                        onClick = onFocusClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.home_focus_action),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayProgressPill(
    progress: Float,
    completedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Text(
                text = "$completedCount/$totalCount",
                style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun VerticalTimeline(
    tasks: List<Task>,
    categories: List<Category>,
    selectedDate: LocalDate,
    currentDateTime: LocalDateTime,
    onTaskClick: (Task) -> Unit,
    onToggle: (Task, Boolean) -> Unit,
    onDelete: (Task) -> Unit,
    onCancel: (Task) -> Unit,
    onFocusClick: (Task) -> Unit,
    onAddTask: (Int) -> Unit
) {
    val hourHeight = 72.dp
    val scrollState = rememberScrollState()
    val dayStart = remember(selectedDate) { selectedDate.atStartOfDay() }
    val dayEnd = dayStart.plusDays(1)

    val isToday = selectedDate == currentDateTime.toLocalDate()
    val currentHour = currentDateTime.hour

    val visibleHours = remember(selectedDate, currentHour, tasks, isToday) {
        val localDayStart = selectedDate.atStartOfDay()
        val localDayEnd = localDayStart.plusDays(1)
        (0..23).filter { hour ->
            if (!isToday || hour >= currentHour) {
                true
            } else {
                val hourStart = localDayStart.plusHours(hour.toLong())
                val hourEnd = if (hour == 23) localDayEnd else hourStart.plusHours(1)
                tasks.any { task ->
                    val start = task.startDateTime
                    start != null && start >= hourStart && start < hourEnd
                }
            }
        }
    }

    data class TimelineTask(
        val task: Task,
        val effectiveStart: LocalDateTime,
        val effectiveEnd: LocalDateTime,
        val color: Color?
    )

    val rawTimelineTasks = tasks.mapNotNull { task ->
        val start = task.startDateTime ?: return@mapNotNull null
        val end = task.endDateTime ?: start.plusHours(1)
        if (end <= dayStart || start >= dayEnd) return@mapNotNull null
        val adjustedStart = if (start.isBefore(dayStart)) dayStart else start
        val adjustedEnd = if (end.isAfter(dayEnd)) dayEnd else end
        val categoryColor = categories.find { it.id == task.categoryId }?.color?.let {
            runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
        }
        TimelineTask(task, adjustedStart, adjustedEnd, categoryColor)
    }.sortedBy { it.effectiveStart }

    data class TimelineTaskSlot(
        val task: Task,
        val effectiveStart: LocalDateTime,
        val effectiveEnd: LocalDateTime,
        val color: Color?,
        val slotIndex: Int,
        var parallelCount: Int
    )

    val slottedTasks = mutableListOf<TimelineTaskSlot>()
    val active = mutableListOf<TimelineTaskSlot>()
    rawTimelineTasks.forEach { current ->
        active.removeAll { it.effectiveEnd <= current.effectiveStart }
        val usedSlots = active.map { it.slotIndex }.toMutableSet()
        val nextSlot = generateSequence(0) { it + 1 }.first { it !in usedSlots }
        val slotted = TimelineTaskSlot(current.task, current.effectiveStart, current.effectiveEnd, current.color, nextSlot, 1)
        active.add(slotted)
        active.forEach { it.parallelCount = max(it.parallelCount, active.size) }
        slottedTasks.add(slotted)
    }

    val totalVisibleHours = visibleHours.size.coerceAtLeast(1)
    val totalHeight = hourHeight * totalVisibleHours

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 88.dp)
    ) {
        Row(
            modifier = Modifier
                .height(totalHeight)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp)
        ) {
            // Left time axis
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight()
            ) {
                visibleHours.forEach { hour ->
                    val isCurrentHour = isToday && hour == currentHour
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(hourHeight),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "%02d:00", hour),
                            style = TabularTimeTextStyle.copy(
                                fontWeight = if (isCurrentHour) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isCurrentHour) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            },
                            modifier = Modifier.padding(top = 2.dp, end = 8.dp)
                        )
                    }
                }
            }

            // Right timeline canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val density = LocalDensity.current
                val slotHeight = maxHeight / totalVisibleHours
                val minuteHeight = slotHeight / 60f
                val outlineColor = MaterialTheme.colorScheme.outlineVariant
                val minuteHeightPx = with(density) { minuteHeight.toPx() }
                val slotHeightPx = with(density) { slotHeight.toPx() }
                var autoScrolled by remember(selectedDate) { mutableStateOf(false) }

                val firstVisibleHour = visibleHours.firstOrNull() ?: 0
                val hiddenHoursBeforeFirst = firstVisibleHour

                LaunchedEffect(selectedDate, maxHeight, autoScrolled, visibleHours) {
                    if (!autoScrolled && maxHeight > 0.dp) {
                        if (selectedDate == currentDateTime.toLocalDate()) {
                            val minutes = currentDateTime.hour * 60 + currentDateTime.minute
                            val adjustedMinutes = minutes - (hiddenHoursBeforeFirst * 60)
                            val targetPx = (minuteHeightPx * adjustedMinutes.coerceAtLeast(0) - slotHeightPx * 0.5f)
                                .toInt()
                                .coerceAtLeast(0)
                            scrollState.scrollTo(targetPx)
                        } else {
                            scrollState.scrollTo(0)
                        }
                        autoScrolled = true
                    }
                }

                // Hour background lanes
                Column(modifier = Modifier.matchParentSize()) {
                    visibleHours.forEach { hour ->
                        val hourStart = dayStart.plusHours(hour.toLong())
                        val hourEnd = if (hour == 23) dayEnd else hourStart.plusHours(1)
                        val occupied = slottedTasks.any {
                            it.effectiveStart < hourEnd && it.effectiveEnd > hourStart
                        }

                        HourSlotLane(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(slotHeight),
                            showAddHint = !occupied,
                            hour = hour,
                            outlineColor = outlineColor,
                            isCurrent = isToday && currentHour == hour,
                            onAddTask = onAddTask
                        )
                    }
                }

                // Task cards positioned proportionally
                slottedTasks.forEach { item ->
                    val taskHour = item.effectiveStart.hour
                    if (!visibleHours.contains(taskHour)) return@forEach

                    val startMinutes = Duration.between(dayStart, item.effectiveStart).toMinutes().coerceAtLeast(0).toInt()
                    val hiddenMinutesBeforeTask = (0 until taskHour).sumOf { hiddenHour ->
                        if (visibleHours.contains(hiddenHour)) 0L else 60L
                    }.toInt()
                    val adjustedStartMinutes = startMinutes - hiddenMinutesBeforeTask
                    val durationMinutes = Duration.between(item.effectiveStart, item.effectiveEnd).toMinutes().coerceAtLeast(15).toInt()
                    val topOffset = minuteHeight * adjustedStartMinutes.coerceAtLeast(0).toFloat()
                    val cardHeight = (minuteHeight * durationMinutes.toFloat()).coerceAtLeast(52.dp)
                    val category = categories.find { it.id == item.task.categoryId }
                    val width = maxWidth / item.parallelCount
                    val xOffset = width * item.slotIndex

                    Box(
                        modifier = Modifier
                            .width(width)
                            .offset(x = xOffset, y = topOffset)
                            .height(cardHeight)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        SwipeableTaskCard(
                            task = item.task,
                            category = category,
                            onClick = { onTaskClick(item.task) },
                            onToggle = { isCompleted -> onToggle(item.task, isCompleted) },
                            onDelete = { onDelete(item.task) },
                            onCancel = { onCancel(item.task) },
                            onFocusClick = { onFocusClick(item.task) },
                            isTimelineCompact = durationMinutes <= 40 || item.parallelCount > 1,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Live Current-Time Indicator line
                if (isToday && visibleHours.contains(currentHour)) {
                    val hiddenMinutesBeforeNow = (0 until currentHour).sumOf { hiddenHour ->
                        if (visibleHours.contains(hiddenHour)) 0L else 60L
                    }.toInt()
                    val nowMinutes = currentHour * 60 + currentDateTime.minute - hiddenMinutesBeforeNow
                    val lineOffset = minuteHeight * nowMinutes.coerceAtLeast(0).toFloat()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = lineOffset - 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourSlotLane(
    modifier: Modifier,
    showAddHint: Boolean,
    hour: Int,
    outlineColor: Color,
    isCurrent: Boolean,
    onAddTask: (Int) -> Unit
) {
    val currentTint = if (isCurrent) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
    } else {
        Color.Transparent
    }

    Box(
        modifier = modifier
            .background(currentTint)
            .then(if (showAddHint) Modifier.clickable { onAddTask(hour) } else Modifier)
    ) {
        // Subtle top hour divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(outlineColor.copy(alpha = if (isCurrent) 0.55f else 0.3f))
                .align(Alignment.TopStart)
        )

        if (showAddHint) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.add_task),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.home_free_slot_hint, hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
        }
    }
}
