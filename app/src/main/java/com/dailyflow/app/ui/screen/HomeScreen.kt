package com.dailyflow.app.ui.screen

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.calendar.CalendarSyncHelper
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.focus.FocusSessionState
import com.dailyflow.app.focus.FocusStatus
import com.dailyflow.app.ui.components.ActiveFilterPillData
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.CompactFilterBar
import com.dailyflow.app.ui.components.FilterSheetSection
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.MonthCalendarView
import com.dailyflow.app.ui.components.QuickFilterChipData
import com.dailyflow.app.ui.components.QuickAddBottomSheet
import com.dailyflow.app.ui.components.SwipeableTaskCard
import com.dailyflow.app.ui.components.UnifiedFilterBottomSheet
import com.dailyflow.app.ui.components.VoiceCommandSheet
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.TabularTimeTextStyle
import com.dailyflow.app.ui.viewmodel.HomeViewModel
import com.dailyflow.app.ui.viewmodel.RecurringActionDialogState
import com.dailyflow.app.ui.viewmodel.RecurringActionType
import com.dailyflow.app.util.CategoryMatcher
import com.dailyflow.app.util.FilterStateHelper
import com.dailyflow.app.util.FreeSlotFinder
import com.dailyflow.app.util.HeroTaskInfo
import com.dailyflow.app.util.ScheduleShiftHelper
import com.dailyflow.app.util.TagParser
import com.dailyflow.app.util.VoiceCommand
import com.dailyflow.app.util.VoiceCommandRouter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    navController: NavController,
    viewModel: HomeViewModel = hiltViewModel(),
    openQuickAddOnStart: Boolean = false,
    openVoiceOnStart: Boolean = false,
    onQuickAddOpened: () -> Unit = {},
    onVoiceOpened: () -> Unit = {}
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val visibleMonth by viewModel.visibleMonth.collectAsState()
    val tasks by viewModel.tasksForSelectedDate.collectAsState()
    val monthTasks by viewModel.monthTasks.collectAsState()
    val allActiveTasks by viewModel.allActiveTasks.collectAsState()
    val weekTaskDates by viewModel.weekTaskDates.collectAsState()
    val notes by viewModel.notesForSelectedDate.collectAsState()
    val monthNotes by viewModel.monthNotes.collectAsState()
    val overdueTasks by viewModel.overdueTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val dailyProgress by viewModel.dailyProgress.collectAsState()
    val focusState by viewModel.focusState.collectAsState()
    val defaultReminderMinutes by viewModel.defaultReminderMinutes.collectAsState()
    val externalEvents by viewModel.externalEventsForSelectedDate.collectAsState()
    val writableCalendars by viewModel.writableCalendars.collectAsState()
    val calendarSyncSettings by viewModel.calendarSyncSettings.collectAsState()
    val suggestedTags by viewModel.suggestedTags.collectAsState()

    val (allDayExternalEvents, timedExternalEvents) = remember(externalEvents) {
        CalendarSyncHelper.splitAllDayAndTimedEvents(externalEvents)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCalendarEvents()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isMonthView by remember { mutableStateOf(false) }
    var showDayLensSheet by remember { mutableStateOf(false) }
    var lensCategoryId by remember { mutableStateOf<String?>(null) }
    var lensTag by remember { mutableStateOf<String?>(null) }
    var hideCompletedInLens by remember { mutableStateOf(false) }
    var showQuickAdd by remember { mutableStateOf(false) }
    var showVoiceCommandSheet by remember { mutableStateOf(false) }
    var pendingVoiceDisambiguation by remember { mutableStateOf<Pair<VoiceCommand, List<Task>>?>(null) }
    var quickAddInitialTime by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var showRecurringActionDialog by remember { mutableStateOf(false) }
    var recurringDialogState by remember { mutableStateOf<RecurringActionDialogState?>(null) }

    val selectedLocalDate = selectedDate.toLocalDate()
    val today = LocalDate.now()
    val isToday = selectedLocalDate == today

    fun nextSuggestedStartTime(): LocalTime {
        val candidateTasks = if (tasks.isNotEmpty()) tasks else allActiveTasks
        return FreeSlotFinder.findNextFreeSlot(
            date = selectedLocalDate,
            existingTasks = candidateTasks,
            externalEvents = timedExternalEvents,
            durationMinutes = 60,
            now = LocalDateTime.now()
        )
    }

    LaunchedEffect(openQuickAddOnStart) {
        if (openQuickAddOnStart) {
            quickAddInitialTime = nextSuggestedStartTime()
            showQuickAdd = true
            onQuickAddOpened()
        }
    }

    LaunchedEffect(openVoiceOnStart) {
        if (openVoiceOnStart) {
            showVoiceCommandSheet = true
            onVoiceOpened()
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

    val lensFilterCount = remember(lensCategoryId, lensTag, hideCompletedInLens) {
        FilterStateHelper.countActiveDayLensFilters(
            categoryId = lensCategoryId,
            tag = lensTag,
            hideCompleted = hideCompletedInLens
        )
    }
    val isLensActive = lensFilterCount > 0
    val displayedTasks = remember(tasks, lensCategoryId, lensTag, hideCompletedInLens) {
        if (!isLensActive) {
            tasks
        } else {
            tasks.filter { task ->
                val catOk = lensCategoryId == null || task.categoryId == lensCategoryId
                val tagOk = lensTag == null || task.tags.any { it.equals(lensTag, ignoreCase = true) }
                val completedOk = !hideCompletedInLens || task.status != TaskStatus.COMPLETED
                catOk && tagOk && completedOk
            }
        }
    }
    val displayedMonthTasks = remember(monthTasks, lensCategoryId, lensTag, hideCompletedInLens) {
        if (!isLensActive) {
            monthTasks
        } else {
            monthTasks.filter { task ->
                val catOk = lensCategoryId == null || task.categoryId == lensCategoryId
                val tagOk = lensTag == null || task.tags.any { it.equals(lensTag, ignoreCase = true) }
                val completedOk = !hideCompletedInLens || task.status != TaskStatus.COMPLETED
                catOk && tagOk && completedOk
            }
        }
    }
    val displayedMonthNotes = remember(monthNotes, lensCategoryId, lensTag, hideCompletedInLens) {
        if (!isLensActive) {
            monthNotes
        } else {
            monthNotes.filter { note ->
                val catOk = lensCategoryId == null || note.categoryId == lensCategoryId
                val tagOk = lensTag == null || note.tags.any { it.equals(lensTag, ignoreCase = true) }
                val completedOk = !hideCompletedInLens || !note.isCompleted
                catOk && tagOk && completedOk
            }
        }
    }
    val displayedDayNotes = remember(notes, lensCategoryId, lensTag, hideCompletedInLens) {
        if (!isLensActive) {
            notes
        } else {
            notes.filter { note ->
                val catOk = lensCategoryId == null || note.categoryId == lensCategoryId
                val tagOk = lensTag == null || note.tags.any { it.equals(lensTag, ignoreCase = true) }
                val completedOk = !hideCompletedInLens || !note.isCompleted
                catOk && tagOk && completedOk
            }
        }
    }
    val dayAvailableTags = remember(tasks) {
        TagParser.collectSuggestions(tasks.map { it.tags }, limit = 12)
    }
    val activeTaskCategories = remember(categories) {
        categories.filter { !it.isArchived && it.forTasks }
    }

    val heroInfo = remember(displayedTasks, currentDateTime, isToday) {
        if (isToday) ScheduleShiftHelper.findHeroTask(displayedTasks, currentDateTime) else null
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

    fun postponeTaskToTomorrowWithUndo(task: Task) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.rescheduleTaskToTomorrow(task)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.task_postponed_tomorrow_snackbar, task.title),
                actionLabel = context.getString(R.string.voice_cmd_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreTask(task)
            }
        }
    }

    fun applyVoiceTaskAction(command: VoiceCommand, task: Task) {
        when (command) {
            is VoiceCommand.CompleteTask -> {
                viewModel.toggleTaskCompletion(task.id, true)
                coroutineScope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.voice_cmd_completed, task.title),
                        actionLabel = context.getString(R.string.voice_cmd_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.toggleTaskCompletion(task.id, false)
                    }
                }
            }
            is VoiceCommand.StartFocus -> {
                viewModel.startFocusImmediately(task)
                navController.navigate(Screen.Focus.createRoute(task.id))
            }
            is VoiceCommand.RescheduleTomorrow -> {
                viewModel.rescheduleTaskToTomorrow(task)
                coroutineScope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.voice_cmd_moved_tomorrow, task.title),
                        actionLabel = context.getString(R.string.voice_cmd_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreTask(task)
                    }
                }
            }
            else -> Unit
        }
    }

    fun executeVoiceCommand(spokenText: String) {
        showVoiceCommandSheet = false
        val command = VoiceCommandRouter.parseCommand(spokenText, LocalDateTime.now())
        val searchPoolToday = tasks
        val searchPoolAll = allActiveTasks

        when (command) {
            is VoiceCommand.CompleteTask,
            is VoiceCommand.RescheduleTomorrow -> {
                val query = when (command) {
                    is VoiceCommand.CompleteTask -> command.query
                    is VoiceCommand.RescheduleTomorrow -> command.query
                    else -> ""
                }
                val matches = VoiceCommandRouter.findMatchingTasks(query, searchPoolToday)
                    .ifEmpty { VoiceCommandRouter.findMatchingTasks(query, searchPoolAll) }
                when {
                    matches.isEmpty() -> coroutineScope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.voice_cmd_not_found, query))
                    }
                    matches.size == 1 -> applyVoiceTaskAction(command, matches.first())
                    else -> pendingVoiceDisambiguation = command to matches
                }
            }
            is VoiceCommand.StartFocus -> {
                if (command.query.isBlank()) {
                    val target = heroInfo?.task ?: tasks.firstOrNull { it.status == TaskStatus.PENDING }
                    if (target != null) {
                        applyVoiceTaskAction(command, target)
                    } else {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.voice_cmd_nothing_to_shift))
                        }
                    }
                } else {
                    val matches = VoiceCommandRouter.findMatchingTasks(command.query, searchPoolToday)
                        .ifEmpty { VoiceCommandRouter.findMatchingTasks(command.query, searchPoolAll) }
                    when {
                        matches.isEmpty() -> coroutineScope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.voice_cmd_not_found, command.query))
                        }
                        matches.size == 1 -> applyVoiceTaskAction(command, matches.first())
                        else -> pendingVoiceDisambiguation = command to matches
                    }
                }
            }
            is VoiceCommand.ShiftSchedule -> {
                val anchor = heroInfo?.task ?: tasks.firstOrNull { it.status == TaskStatus.PENDING && it.startDateTime != null }
                if (anchor != null) {
                    coroutineScope.launch {
                        val count = viewModel.shiftScheduleFromTask(anchor.id, command.shiftMinutes.toLong())
                        if (count > 0) {
                            snackbarHostState.showSnackbar(context.getString(R.string.home_shift_done, count))
                        }
                    }
                } else {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.voice_cmd_nothing_to_shift))
                    }
                }
            }
            is VoiceCommand.CreateNote -> {
                val catMatch = CategoryMatcher.match(
                    text = command.parsedNote.title,
                    categories = categories,
                    forTasks = false,
                    forNotes = true
                )
                val afterCat = if (catMatch.matchedExplicitly) catMatch.cleanedText else command.parsedNote.title
                val tagExtract = TagParser.extract(afterCat)
                val finalNoteTitle = if (tagExtract.tags.isNotEmpty()) tagExtract.cleanedText else afterCat
                viewModel.quickAddNote(
                    title = finalNoteTitle,
                    content = if (command.parsedNote.content != command.parsedNote.title) command.parsedNote.content else "",
                    categoryId = catMatch.category?.id,
                    dateTime = (command.parsedNote.date ?: selectedLocalDate).atStartOfDay(),
                    isChecklist = command.isChecklist,
                    tags = tagExtract.tags
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.voice_cmd_note_created, finalNoteTitle)
                    )
                }
            }
            is VoiceCommand.CreateTask -> {
                val parsed = command.parsedTask
                val titleCatMatch = CategoryMatcher.match(
                    text = parsed.title,
                    categories = categories,
                    forTasks = true,
                    forNotes = false
                )
                val resolvedCategory = titleCatMatch.category ?: CategoryMatcher.match(
                    text = command.rawText,
                    categories = categories,
                    forTasks = true,
                    forNotes = false
                ).category
                val afterCat = if (titleCatMatch.matchedExplicitly) titleCatMatch.cleanedText else parsed.title
                val tagExtract = TagParser.extract(afterCat)
                val finalTaskTitle = if (tagExtract.tags.isNotEmpty()) tagExtract.cleanedText else afterCat
                val startDt = parsed.dateTime ?: LocalDateTime.of(selectedLocalDate, nextSuggestedStartTime())
                val duration = (parsed.durationMinutes ?: resolvedCategory?.defaultDurationMinutes ?: 60).toLong()
                val endDt = startDt.plusMinutes(duration)
                val defaultCalId = calendarSyncSettings.defaultExportCalendarId?.takeIf { id ->
                    writableCalendars.any { it.id == id }
                }
                val resolvedCalId = resolvedCategory?.defaultCalendarId?.takeIf { id ->
                    writableCalendars.any { it.id == id }
                } ?: defaultCalId
                viewModel.quickAddTask(
                    title = finalTaskTitle,
                    description = parsed.description,
                    startDateTime = startDt,
                    endDateTime = endDt,
                    categoryId = resolvedCategory?.id,
                    priority = parsed.priority,
                    reminderEnabled = false,
                    reminderMinutes = null,
                    externalCalendarId = resolvedCalId,
                    tags = tagExtract.tags
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.voice_cmd_task_created, finalTaskTitle)
                    )
                }
            }
        }
    }

    val hasBg = LocalHasActiveBackground.current

    val exportSelectedDayPlan: () -> Unit = {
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

    Scaffold(
        containerColor = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background,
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
            // Expressive Header (single unified Day ↔ Month calendar toggle on date title)
            DayHeaderBar(
                selectedDate = selectedLocalDate,
                visibleMonth = visibleMonth,
                isToday = isToday && (!isMonthView || visibleMonth == YearMonth.from(today)),
                isMonthView = isMonthView,
                progressPercent = (animatedProgress * 100f).roundToInt(),
                completedCount = completedTaskCount,
                totalCount = activeTaskCount,
                isLensActive = isLensActive,
                locale = currentLocale,
                onToggleMonthView = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!isMonthView) {
                        viewModel.selectMonth(YearMonth.from(selectedLocalDate))
                    }
                    isMonthView = !isMonthView
                },
                onTodayClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectToday()
                },
                onOpenFilters = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDayLensSheet = true
                },
                onVoiceClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showVoiceCommandSheet = true
                }
            )

            // Interactive Week Strip (Day mode only)
            AnimatedVisibility(
                visible = !isMonthView,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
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
            }

            // Unified Day Lens Filter Bar (shown automatically when filters are active)
            AnimatedVisibility(
                visible = isLensActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val darkTheme = isAppInDarkTheme()
                val dayQuickChips = listOf(
                    QuickFilterChipData(
                        key = "hide_completed",
                        label = stringResource(R.string.filters_hide_completed),
                        selected = hideCompletedInLens,
                        icon = Icons.Default.VisibilityOff,
                        onClick = { hideCompletedInLens = !hideCompletedInLens }
                    )
                )
                val dayActivePills = buildList {
                    lensCategoryId?.let { catId ->
                        val cat = categories.find { it.id == catId }
                        if (cat != null) {
                            val catContent = CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                            val catContainer = CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                            add(
                                ActiveFilterPillData(
                                    key = "lens_cat_${cat.id}",
                                    label = cat.name,
                                    containerColor = catContainer,
                                    contentColor = catContent,
                                    leadingContent = {
                                        CategoryIcon(iconKey = cat.icon, tint = catContent, size = 14.dp)
                                    },
                                    onRemove = { lensCategoryId = null }
                                )
                            )
                        }
                    }
                    if (!lensTag.isNullOrBlank()) {
                        add(
                            ActiveFilterPillData(
                                key = "lens_tag_$lensTag",
                                label = "#$lensTag",
                                onRemove = { lensTag = null }
                            )
                        )
                    }
                }
                CompactFilterBar(
                    activeFilterCount = lensFilterCount,
                    onOpenFilters = { showDayLensSheet = true },
                    onResetAll = {
                        lensCategoryId = null
                        lensTag = null
                        hideCompletedInLens = false
                    },
                    quickChips = dayQuickChips,
                    activePills = dayActivePills,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                )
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

            Crossfade(
                targetState = isMonthView,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "home_mode_crossfade"
            ) { monthMode ->
                if (monthMode) {
                    MonthCalendarView(
                        visibleMonth = visibleMonth,
                        selectedDate = selectedLocalDate,
                        today = today,
                        currentDateTime = currentDateTime,
                        monthTasks = displayedMonthTasks,
                        monthNotes = displayedMonthNotes,
                        selectedDayTasks = displayedTasks,
                        selectedDayNotes = displayedDayNotes,
                        categories = categories,
                        locale = currentLocale,
                        onSelectDate = { date ->
                            viewModel.updateSelectedDate(date.atStartOfDay())
                        },
                        onPreviousMonth = { viewModel.selectPreviousMonth() },
                        onNextMonth = { viewModel.selectNextMonth() },
                        onOpenDayTimeline = { date ->
                            viewModel.updateSelectedDate(date.atStartOfDay())
                            isMonthView = false
                        },
                        onTaskClick = { task ->
                            navController.navigate(Screen.TaskDetail.createRoute(task.id, null))
                        },
                        onTaskToggle = { task, isCompleted ->
                            viewModel.toggleTaskCompletion(task.id, isCompleted)
                        },
                        onTaskDelete = { task -> viewModel.deleteTask(task.id) },
                        onTaskCancel = { task -> viewModel.cancelTask(task.id) },
                        onTaskFocus = { task ->
                            navController.navigate(Screen.Focus.createRoute(task.id))
                        },
                        onTaskPostponeTomorrow = { task ->
                            postponeTaskToTomorrowWithUndo(task)
                        },
                        onNoteClick = { note ->
                            navController.navigate(Screen.NoteDetail.createRoute(note.id, null))
                        },
                        onAddForSelectedDate = {
                            quickAddInitialTime = nextSuggestedStartTime()
                            showQuickAdd = true
                        }
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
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
                                onPostponeTomorrow = {
                                    postponeTaskToTomorrowWithUndo(heroInfo.task)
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

                        // All-day Google Calendar events strip
                        if (allDayExternalEvents.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(allDayExternalEvents, key = { "${it.eventId}_${it.calendarId}" }) { event ->
                                    val eventColor = Color(event.color)
                                    Surface(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(DeviceCalendarRepository.buildOpenEventIntent(event.eventId))
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = eventColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, eventColor.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Event,
                                                contentDescription = null,
                                                tint = eventColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = event.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Timeline canvas
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            VerticalTimeline(
                                tasks = displayedTasks,
                                externalEvents = if (isLensActive) emptyList() else timedExternalEvents,
                                categories = categories,
                                selectedDate = selectedLocalDate,
                                currentDateTime = currentDateTime,
                                onTaskClick = { task ->
                                    navController.navigate(Screen.TaskDetail.createRoute(task.id, null))
                                },
                                onExternalEventClick = { event ->
                                    runCatching {
                                        context.startActivity(DeviceCalendarRepository.buildOpenEventIntent(event.eventId))
                                    }
                                },
                                onToggle = { task, isCompleted ->
                                    viewModel.toggleTaskCompletion(task.id, isCompleted)
                                },
                                onDelete = { task -> viewModel.deleteTask(task.id) },
                                onCancel = { task -> viewModel.cancelTask(task.id) },
                                onFocusClick = { task ->
                                    navController.navigate(Screen.Focus.createRoute(task.id))
                                },
                                onPostponeTomorrow = { task ->
                                    postponeTaskToTomorrowWithUndo(task)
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
            }
        }
    }

    if (showDayLensSheet) {
        val darkTheme = isAppInDarkTheme()
        UnifiedFilterBottomSheet(
            title = stringResource(R.string.filters_sheet_title),
            activeFilterCount = lensFilterCount,
            resultCountText = stringResource(R.string.filters_show_results, displayedTasks.size),
            onReset = {
                lensCategoryId = null
                lensTag = null
                hideCompletedInLens = false
            },
            onDismiss = { showDayLensSheet = false }
        ) {
            if (activeTaskCategories.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_categories),
                    icon = Icons.AutoMirrored.Filled.Label
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeTaskCategories.forEach { cat ->
                            val isSelected = lensCategoryId == cat.id
                            val contentColor = remember(cat.color, darkTheme) {
                                CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                            }
                            val containerColor = remember(cat.color, darkTheme) {
                                CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    lensCategoryId = if (isSelected) null else cat.id
                                },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    CategoryIcon(iconKey = cat.icon, tint = contentColor, size = 15.dp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = containerColor,
                                    selectedLabelColor = contentColor
                                ),
                                label = { Text(cat.name, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            if (dayAvailableTags.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_tags),
                    icon = Icons.Default.Tag
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dayAvailableTags.forEach { tag ->
                            FilterChip(
                                selected = lensTag.equals(tag, ignoreCase = true),
                                onClick = {
                                    lensTag = if (lensTag.equals(tag, ignoreCase = true)) null else tag
                                },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("#$tag", maxLines = 1) }
                            )
                        }
                    }
                }
            }

            FilterSheetSection(
                title = stringResource(R.string.filters_section_display),
                icon = Icons.Default.Visibility
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.filters_hide_completed),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = hideCompletedInLens,
                            onCheckedChange = { hideCompletedInLens = it }
                        )
                    }
                }
            }

            // Export daily plan action inside sheet (keeps Home top bar clean and uncluttered)
            Surface(
                onClick = {
                    showDayLensSheet = false
                    exportSelectedDayPlan()
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.export_daily_plan),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showQuickAdd) {
        QuickAddBottomSheet(
            initialDate = selectedLocalDate,
            initialStartTime = quickAddInitialTime,
            categories = categories,
            defaultReminderMinutes = defaultReminderMinutes,
            writableCalendars = writableCalendars,
            defaultCalendarId = calendarSyncSettings.defaultExportCalendarId,
            suggestedTags = suggestedTags,
            existingTasks = allActiveTasks,
            externalEvents = timedExternalEvents,
            onDismiss = { showQuickAdd = false },
            onCreateTask = { title, description, startDt, endDt, categoryId, priority, reminderEnabled, reminderMinutes, externalCalendarId, tags ->
                viewModel.quickAddTask(
                    title = title,
                    description = description,
                    startDateTime = startDt,
                    endDateTime = endDt,
                    categoryId = categoryId,
                    priority = priority,
                    reminderEnabled = reminderEnabled,
                    reminderMinutes = reminderMinutes,
                    externalCalendarId = externalCalendarId,
                    tags = tags
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.quick_add_task_created))
                }
            },
            onCreateNote = { title, content, categoryId, dateTime, isChecklist, tags ->
                viewModel.quickAddNote(
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    dateTime = dateTime,
                    isChecklist = isChecklist,
                    tags = tags
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.quick_add_note_created))
                }
            },
            onOpenFullTaskForm = { draft ->
                viewModel.stageTaskDraft(draft)
                navController.navigate(
                    Screen.TaskDetail.createRoute(
                        taskId = null,
                        selectedDate = draft.date.toString(),
                        startTime = draft.startTime.toString(),
                        endTime = draft.endTime.toString()
                    )
                )
            },
            onOpenFullNoteForm = { draft ->
                viewModel.stageNoteDraft(draft)
                navController.navigate(Screen.NoteDetail.createRoute(null, draft.categoryId))
            },
            onCreateCategory = { draft, onCreated ->
                viewModel.createQuickCategory(draft, onCreated)
            }
        )
    }

    if (showVoiceCommandSheet) {
        VoiceCommandSheet(
            onDismiss = { showVoiceCommandSheet = false },
            onCommandSpoken = { spoken -> executeVoiceCommand(spoken) }
        )
    }

    pendingVoiceDisambiguation?.let { (command, matches) ->
        AlertDialog(
            onDismissRequest = { pendingVoiceDisambiguation = null },
            title = { Text(stringResource(R.string.voice_cmd_choose_task_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    matches.forEach { candidate ->
                        val timeText = candidate.startDateTime?.format(DateTimeFormatter.ofPattern("HH:mm")).orEmpty()
                        TextButton(
                            onClick = {
                                pendingVoiceDisambiguation = null
                                applyVoiceTaskAction(command, candidate)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = candidate.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (timeText.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = timeText,
                                        style = TabularTimeTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingVoiceDisambiguation = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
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
    visibleMonth: YearMonth,
    isToday: Boolean,
    isMonthView: Boolean,
    progressPercent: Int,
    completedCount: Int,
    totalCount: Int,
    isLensActive: Boolean,
    locale: Locale,
    onToggleMonthView: () -> Unit,
    onTodayClick: () -> Unit,
    onOpenFilters: () -> Unit,
    onVoiceClick: () -> Unit
) {
    val headerTitle = remember(selectedDate, visibleMonth, isMonthView, locale) {
        if (isMonthView) {
            val monthName = visibleMonth.month
                .getDisplayName(TextStyle.FULL_STANDALONE, locale)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            "$monthName ${visibleMonth.year}"
        } else {
            selectedDate.format(DateTimeFormatter.ofPattern("d MMMM", locale))
        }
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
                .clickable(onClick = onToggleMonthView)
                .padding(vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = if (isMonthView) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isMonthView) {
                        stringResource(R.string.home_mode_day)
                    } else {
                        stringResource(R.string.home_mode_month)
                    },
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            val subtitle = when {
                isMonthView -> stringResource(R.string.home_mode_month)
                totalCount > 0 -> "$dayOfWeek · ${stringResource(R.string.home_day_progress_percent, progressPercent)}"
                else -> dayOfWeek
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
        } else if (!isMonthView && totalCount > 0) {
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

        IconButton(onClick = onOpenFilters) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = stringResource(R.string.day_lens_cd),
                    tint = if (isLensActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (isLensActive) {
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        IconButton(onClick = onVoiceClick) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = stringResource(R.string.voice_input_cd),
                tint = MaterialTheme.colorScheme.primary
            )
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
    onPostponeTomorrow: () -> Unit,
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

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onPostponeTomorrow,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventRepeat,
                            contentDescription = stringResource(R.string.task_action_tomorrow),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = onShift15Min,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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

private sealed interface TimelineEntry {
    val effectiveStart: LocalDateTime
    val effectiveEnd: LocalDateTime

    data class TaskEntry(
        val task: Task,
        override val effectiveStart: LocalDateTime,
        override val effectiveEnd: LocalDateTime
    ) : TimelineEntry

    data class CalendarEntry(
        val event: ExternalCalendarEvent,
        override val effectiveStart: LocalDateTime,
        override val effectiveEnd: LocalDateTime
    ) : TimelineEntry
}

@Composable
private fun VerticalTimeline(
    tasks: List<Task>,
    externalEvents: List<ExternalCalendarEvent>,
    categories: List<Category>,
    selectedDate: LocalDate,
    currentDateTime: LocalDateTime,
    onTaskClick: (Task) -> Unit,
    onExternalEventClick: (ExternalCalendarEvent) -> Unit,
    onToggle: (Task, Boolean) -> Unit,
    onDelete: (Task) -> Unit,
    onCancel: (Task) -> Unit,
    onFocusClick: (Task) -> Unit,
    onPostponeTomorrow: (Task) -> Unit,
    onAddTask: (Int) -> Unit
) {
    val hourHeight = 72.dp
    val scrollState = rememberScrollState()
    val dayStart = remember(selectedDate) { selectedDate.atStartOfDay() }
    val dayEnd = dayStart.plusDays(1)

    val isToday = selectedDate == currentDateTime.toLocalDate()
    val currentHour = currentDateTime.hour

    val visibleHours = remember(selectedDate, currentHour, tasks, externalEvents, isToday) {
        val localDayStart = selectedDate.atStartOfDay()
        val localDayEnd = localDayStart.plusDays(1)
        (0..23).filter { hour ->
            if (!isToday || hour >= currentHour) {
                true
            } else {
                val hourStart = localDayStart.plusHours(hour.toLong())
                val hourEnd = if (hour == 23) localDayEnd else hourStart.plusHours(1)
                val hasTasks = tasks.any { task ->
                    val start = task.startDateTime
                    start != null && start >= hourStart && start < hourEnd
                }
                val hasEvents = externalEvents.any { event ->
                    event.startDateTime >= hourStart && event.startDateTime < hourEnd
                }
                hasTasks || hasEvents
            }
        }
    }

    val rawEntries: List<TimelineEntry> = buildList {
        tasks.forEach { task ->
            val start = task.startDateTime ?: return@forEach
            val end = task.endDateTime ?: start.plusHours(1)
            if (end <= dayStart || start >= dayEnd) return@forEach
            val adjustedStart = if (start.isBefore(dayStart)) dayStart else start
            val adjustedEnd = if (end.isAfter(dayEnd)) dayEnd else end
            add(TimelineEntry.TaskEntry(task, adjustedStart, adjustedEnd))
        }
        externalEvents.forEach { event ->
            val start = event.startDateTime
            val end = event.endDateTime
            if (end <= dayStart || start >= dayEnd) return@forEach
            val adjustedStart = if (start.isBefore(dayStart)) dayStart else start
            val adjustedEnd = if (end.isAfter(dayEnd)) dayEnd else end
            add(TimelineEntry.CalendarEntry(event, adjustedStart, adjustedEnd))
        }
    }.sortedBy { it.effectiveStart }

    data class SlottedEntry(
        val entry: TimelineEntry,
        val slotIndex: Int,
        var parallelCount: Int
    )

    val slottedEntries = mutableListOf<SlottedEntry>()
    val active = mutableListOf<SlottedEntry>()
    rawEntries.forEach { current ->
        active.removeAll { it.entry.effectiveEnd <= current.effectiveStart }
        val usedSlots = active.map { it.slotIndex }.toMutableSet()
        val nextSlot = generateSequence(0) { it + 1 }.first { it !in usedSlots }
        val slotted = SlottedEntry(current, nextSlot, 1)
        active.add(slotted)
        active.forEach { it.parallelCount = max(it.parallelCount, active.size) }
        slottedEntries.add(slotted)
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
                        val occupied = slottedEntries.any {
                            it.entry.effectiveStart < hourEnd && it.entry.effectiveEnd > hourStart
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

                // Task & Calendar cards positioned proportionally
                slottedEntries.forEach { slotted ->
                    val entry = slotted.entry
                    val entryHour = entry.effectiveStart.hour
                    if (!visibleHours.contains(entryHour)) return@forEach

                    val startMinutes = Duration.between(dayStart, entry.effectiveStart).toMinutes().coerceAtLeast(0).toInt()
                    val hiddenMinutesBefore = (0 until entryHour).sumOf { hiddenHour ->
                        if (visibleHours.contains(hiddenHour)) 0L else 60L
                    }.toInt()
                    val adjustedStartMinutes = startMinutes - hiddenMinutesBefore
                    val durationMinutes = Duration.between(entry.effectiveStart, entry.effectiveEnd).toMinutes().coerceAtLeast(15).toInt()
                    val topOffset = minuteHeight * adjustedStartMinutes.coerceAtLeast(0).toFloat()
                    val cardHeight = (minuteHeight * durationMinutes.toFloat()).coerceAtLeast(52.dp)
                    val width = maxWidth / slotted.parallelCount
                    val xOffset = width * slotted.slotIndex

                    Box(
                        modifier = Modifier
                            .width(width)
                            .offset(x = xOffset, y = topOffset)
                            .height(cardHeight)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        when (entry) {
                            is TimelineEntry.TaskEntry -> {
                                val category = categories.find { it.id == entry.task.categoryId }
                                SwipeableTaskCard(
                                    task = entry.task,
                                    category = category,
                                    onClick = { onTaskClick(entry.task) },
                                    onToggle = { isCompleted -> onToggle(entry.task, isCompleted) },
                                    onDelete = { onDelete(entry.task) },
                                    onCancel = { onCancel(entry.task) },
                                    onFocusClick = { onFocusClick(entry.task) },
                                    onPostponeTomorrow = { onPostponeTomorrow(entry.task) },
                                    isTimelineCompact = durationMinutes <= 40 || slotted.parallelCount > 1,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            is TimelineEntry.CalendarEntry -> {
                                ExternalCalendarEventCard(
                                    event = entry.event,
                                    isCompact = durationMinutes <= 40 || slotted.parallelCount > 1,
                                    onClick = { onExternalEventClick(entry.event) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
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
private fun ExternalCalendarEventCard(
    event: ExternalCalendarEvent,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(event.color)
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val timeText = "${event.startDateTime.format(timeFormatter)}–${event.endDateTime.format(timeFormatter)}"

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = if (isCompact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (isCompact) 24.dp else 36.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = event.title,
                        style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isCompact) {
                    Text(
                        text = if (event.calendarName.isNotBlank()) "$timeText · ${event.calendarName}" else timeText,
                        style = TabularTimeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
