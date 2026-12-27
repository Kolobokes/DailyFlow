package com.dailyflow.app.ui.screen

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.*
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.components.CategoryEditorBottomSheet
import com.dailyflow.app.ui.components.DetectedLinksBar
import com.dailyflow.app.ui.components.SpinnerTimePicker
import com.dailyflow.app.ui.components.TagEditorSection
import com.dailyflow.app.ui.components.VoiceInputButton
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.*
import com.dailyflow.app.ui.viewmodel.RecurrenceScopeDialogState
import com.dailyflow.app.ui.viewmodel.TaskDetailViewModel
import com.dailyflow.app.util.RecurrenceUtils
import com.dailyflow.app.util.SubtasksHelper
import com.dailyflow.app.util.VoiceParser
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    navController: NavController,
    viewModel: TaskDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val showPermissionDialog by viewModel.showExactAlarmPermissionDialog.collectAsState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val currentLocale = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }
    val isRussian = remember(currentLocale) { currentLocale.language.equals("ru", ignoreCase = true) }

    val localizedContext = remember(context, currentLocale) {
        val config = Configuration(context.resources.configuration)
        config.setLocale(currentLocale)
        context.createConfigurationContext(config)
    }
    val localizedConfiguration = remember(localizedContext) { localizedContext.resources.configuration }
    val contentScrollState = rememberScrollState()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf<String?>("") }
    var priority by remember { mutableStateOf(Priority.LOW) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    val subtasks = remember { mutableStateListOf<ChecklistItem>() }
    var newSubtaskText by remember { mutableStateOf("") }
    var startDateTime by remember { mutableStateOf<LocalDateTime?>(null) }
    var endDateTime by remember { mutableStateOf<LocalDateTime?>(null) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var calendarMenuExpanded by remember { mutableStateOf(false) }
    var selectedCalendarId by remember { mutableStateOf<Long?>(null) }
    var reminderEnabled by remember { mutableStateOf(false) }
    var reminderMinutes by remember { mutableStateOf("60") }
    var isRecurring by remember { mutableStateOf(false) }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.DAILY) }
    var interval by remember { mutableStateOf("1") }
    var repeatEndType by remember { mutableStateOf(RepeatEndType.NEVER) }
    var repeatEndDate by remember { mutableStateOf<LocalDate?>(null) }
    var repeatOccurrenceCount by remember { mutableStateOf("") }
    var weeklyDays by remember { mutableStateOf(setOf<DayOfWeek>()) }
    var monthlyDayOfMonth by remember { mutableStateOf<Int?>(null) }
    var attachedFileName by remember { mutableStateOf<String?>(null) }
    var attachedFileDisplayName by remember { mutableStateOf<String?>(null) }
    val currentTaskId = remember(uiState.task?.id) {
        uiState.task?.id ?: UUID.randomUUID().toString()
    }

    var previewOccurrences by remember { mutableStateOf(0) }
    val exportTimestampFormatter = remember { DateTimeFormatter.ofPattern("yyyyMMdd_HHmm") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember(currentLocale) { DateTimeFormatter.ofPattern("d MMM", currentLocale) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showRepeatEndDatePicker by remember { mutableStateOf(false) }
    var showScopeDialog by remember { mutableStateOf(false) }
    var scopeDialogState by remember { mutableStateOf<RecurrenceScopeDialogState?>(null) }
    var showCreateCategorySheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val startDatePickerState = rememberDatePickerState()
    val endDatePickerState = rememberDatePickerState(
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val minMillis = startDateTime?.toLocalDate()?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                return minMillis?.let { utcTimeMillis >= it } ?: true
            }
        }
    )
    val repeatEndDatePickerState = rememberDatePickerState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            coroutineScope.launch {
                val fileName = viewModel.copyFileToStorage(it, currentTaskId)
                if (fileName != null) {
                    attachedFileName = fileName
                    try {
                        context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIndex >= 0 && cursor.moveToFirst()) {
                                attachedFileDisplayName = cursor.getString(nameIndex) ?: context.getString(R.string.file_default_name)
                            } else {
                                attachedFileDisplayName = context.getString(R.string.file_default_name)
                            }
                        } ?: run {
                            attachedFileDisplayName = it.path?.substringAfterLast('/') ?: context.getString(R.string.file_default_name)
                        }
                    } catch (e: Exception) {
                        attachedFileDisplayName = context.getString(R.string.file_default_name)
                    }
                    Toast.makeText(context, context.getString(R.string.task_file_attached), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.task_file_attach_error), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var pendingTaskExport by remember { mutableStateOf<String?>(null) }
    val taskExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingTaskExport
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(text.toByteArray(StandardCharsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.task_exported_toast), Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.file_save_error), Toast.LENGTH_SHORT).show()
            }
        }
        pendingTaskExport = null
    }

    LaunchedEffect(Unit) {
        viewModel.navigateBack.collectLatest {
            navController.popBackStack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.recurrenceScopeDialog.collectLatest { state ->
            scopeDialogState = state
            showScopeDialog = true
        }
    }

    LaunchedEffect(uiState.isLoading) {
        if (uiState.isLoading) return@LaunchedEffect
        isRecurring = uiState.isRecurring
        uiState.recurrenceRule?.let { rule ->
            frequency = rule.frequency
            interval = rule.interval.toString()
            repeatEndDate = rule.endDate
            repeatOccurrenceCount = rule.occurrenceCount?.toString() ?: ""
            weeklyDays = rule.daysOfWeek
            monthlyDayOfMonth = rule.dayOfMonth
            repeatEndType = when {
                rule.endDate != null -> RepeatEndType.END_DATE
                rule.occurrenceCount != null -> RepeatEndType.COUNT
                else -> RepeatEndType.NEVER
            }
        }
        if (uiState.isNewTask) {
            val defaultDate = uiState.defaultDate ?: LocalDate.now()
            val defaultStartTime = uiState.defaultStartTime ?: LocalTime.now().plusHours(1).truncatedTo(ChronoUnit.HOURS)
            val defaultEndTime = uiState.defaultEndTime ?: defaultStartTime.plusHours(1)
            reminderMinutes = uiState.defaultReminderMinutes.toString()
            selectedCalendarId = uiState.defaultExportCalendarId?.takeIf { id ->
                uiState.writableCalendars.any { it.id == id }
            }
            startDateTime = LocalDateTime.of(defaultDate, defaultStartTime)
            endDateTime = LocalDateTime.of(defaultDate, defaultEndTime)
        } else if (uiState.task != null) {
            val task = uiState.task!!
            title = task.title
            description = task.description
            priority = task.priority
            selectedCategory = uiState.categories.find { it.id == task.categoryId }
            selectedTags = task.tags
            subtasks.clear()
            task.subtasks?.let { subtasks.addAll(it) }
            selectedCalendarId = task.externalCalendarId
            startDateTime = task.startDateTime
            endDateTime = task.endDateTime
            reminderEnabled = task.reminderEnabled
            reminderMinutes = task.reminderMinutes?.toString() ?: "60"
            attachedFileName = task.attachedFileUri
            if (task.attachedFileUri != null) {
                val file = viewModel.getFile(task.attachedFileUri)
                attachedFileDisplayName = file?.name?.let { fileName ->
                    val taskIdPrefix = "${task.id}_"
                    if (fileName.startsWith(taskIdPrefix)) fileName.removePrefix(taskIdPrefix) else fileName
                } ?: context.getString(R.string.file_default_name)
            } else {
                attachedFileDisplayName = null
            }
        }
        if (frequency in listOf(RecurrenceFrequency.WEEKLY, RecurrenceFrequency.WEEKLY_DAYS) && weeklyDays.isEmpty()) {
            weeklyDays = setOf((startDateTime ?: LocalDateTime.now()).dayOfWeek)
        }
        if (frequency == RecurrenceFrequency.MONTHLY && monthlyDayOfMonth == null) {
            monthlyDayOfMonth = (startDateTime ?: LocalDateTime.now()).dayOfMonth
        }
    }

    LaunchedEffect(startDateTime, frequency, interval, weeklyDays, monthlyDayOfMonth, repeatEndType, repeatEndDate, repeatOccurrenceCount, isRecurring) {
        val rule = buildRecurrenceRule(
            isRecurring = isRecurring,
            frequency = frequency,
            interval = interval.toIntOrNull() ?: 1,
            weeklyDays = weeklyDays,
            monthlyDayOfMonth = monthlyDayOfMonth,
            repeatEndType = repeatEndType,
            repeatEndDate = repeatEndDate,
            repeatOccurrenceCount = repeatOccurrenceCount.toIntOrNull()
        )
        previewOccurrences = if (isRecurring && rule != null) {
            startDateTime?.let { RecurrenceUtils.estimateOccurrences(it, rule) } ?: 0
        } else 0
    }

    val triggerSaveTask: () -> Unit = {
        coroutineScope.launch {
            var finalEndDateTime = endDateTime
            if (startDateTime != null && endDateTime != null && !endDateTime!!.isAfter(startDateTime)) {
                finalEndDateTime = endDateTime!!.plusDays(1)
            }
            val pendingDraftStep = newSubtaskText.trim()
            val allSubtasks = if (pendingDraftStep.isNotEmpty()) {
                subtasks.toList() + ChecklistItem(UUID.randomUUID().toString(), pendingDraftStep, false)
            } else {
                subtasks.toList()
            }

            viewModel.saveTask(
                title = title.trim(),
                description = description,
                categoryId = selectedCategory?.id,
                startDateTime = startDateTime,
                endDateTime = finalEndDateTime,
                reminderEnabled = reminderEnabled,
                reminderMinutes = reminderMinutes.toIntOrNull(),
                priority = priority,
                isRecurring = isRecurring,
                recurrenceRule = buildRecurrenceRule(
                    isRecurring = isRecurring,
                    frequency = frequency,
                    interval = interval.toIntOrNull() ?: 1,
                    weeklyDays = weeklyDays,
                    monthlyDayOfMonth = monthlyDayOfMonth,
                    repeatEndType = repeatEndType,
                    repeatEndDate = repeatEndDate,
                    repeatOccurrenceCount = repeatOccurrenceCount.toIntOrNull()
                ),
                attachedFileName = attachedFileName,
                externalCalendarId = selectedCalendarId,
                tags = selectedTags,
                subtasks = allSubtasks
            )
        }
    }

    val shareCurrentTask: () -> Unit = {
        val shareText = SubtasksHelper.buildTaskShareText(
            title = title,
            description = description,
            startDateTime = startDateTime,
            endDateTime = endDateTime,
            subtasks = subtasks.toList(),
            tags = selectedTags,
            isRussian = isRussian
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.task_detail_share)))
        }
    }

    val today = remember { LocalDate.now() }
    val tomorrow = remember(today) { today.plusDays(1) }
    val activeDate = startDateTime?.toLocalDate() ?: today
    val activeDurationMinutes = remember(startDateTime, endDateTime) {
        val s = startDateTime
        val e = endDateTime
        if (s != null && e != null && e.isAfter(s)) {
            Duration.between(s, e).toMinutes().toInt()
        } else {
            null
        }
    }

    val shiftToDate: (LocalDate) -> Unit = { newDate ->
        val currentStart = startDateTime ?: LocalDateTime.of(newDate, LocalTime.of(9, 0))
        val durMins = activeDurationMinutes?.toLong() ?: 60L
        val updatedStart = LocalDateTime.of(newDate, currentStart.toLocalTime())
        startDateTime = updatedStart
        endDateTime = updatedStart.plusMinutes(durMins)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isNewTask) stringResource(R.string.task_detail_title_new)
                        else stringResource(R.string.task_detail_title_edit),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    if (!uiState.isNewTask && uiState.task != null) {
                        val task = uiState.task!!
                        if (task.status == TaskStatus.PENDING) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    navController.navigate(Screen.Focus.createRoute(task.id))
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.home_focus_action),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.menu))
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (task.status == TaskStatus.PENDING) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.task_action_tomorrow)) },
                                        leadingIcon = { Icon(Icons.Default.EventRepeat, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.postponeCurrentTaskToTomorrow { newStart, newEnd ->
                                                startDateTime = newStart
                                                endDateTime = newEnd
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.task_detail_postponed_tomorrow_toast),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.task_detail_share)) },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        shareCurrentTask()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.task_detail_duplicate)) },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val suffix = context.getString(R.string.task_detail_copy_suffix)
                                        viewModel.duplicateCurrentTask(suffix) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.task_detail_duplicated_toast),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            navController.popBackStack()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.task_detail_export_task)) },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        coroutineScope.launch {
                                            val exportText = viewModel.exportCurrentTask()
                                            if (exportText == null) {
                                                Toast.makeText(context, context.getString(R.string.file_save_error), Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            val baseName = (uiState.task?.title ?: "task").ifBlank { "task" }
                                            val sanitized = baseName.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                                            val timestamp = LocalDateTime.now().format(exportTimestampFormatter)
                                            pendingTaskExport = exportText
                                            taskExportLauncher.launch("${sanitized.ifBlank { "task" }}_$timestamp.txt")
                                        }
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!uiState.isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = triggerSaveTask,
                            enabled = title.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.save),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(contentScrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. HERO TITLE & DESCRIPTION CARD
                SectionCard {
                    if (!uiState.isNewTask && uiState.task != null) {
                        val task = uiState.task!!
                        // Explicit 1-tap Status Switcher (Active / Done / Cancelled)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple(TaskStatus.PENDING, Icons.Default.Schedule, stringResource(R.string.task_detail_status_chip_pending)),
                                Triple(TaskStatus.COMPLETED, Icons.Default.CheckCircle, stringResource(R.string.task_detail_status_chip_completed)),
                                Triple(TaskStatus.CANCELLED, Icons.Default.Cancel, stringResource(R.string.task_detail_status_chip_cancelled))
                            ).forEach { (statusOption, statusIcon, statusLabel) ->
                                val isSelected = task.status == statusOption
                                val statusAccent = when (statusOption) {
                                    TaskStatus.COMPLETED -> CompletedColor
                                    TaskStatus.CANCELLED -> OverdueColor
                                    TaskStatus.PENDING -> MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setTaskStatus(statusOption)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) statusAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (isSelected) BorderStroke(1.2.dp, statusAccent.copy(alpha = 0.55f)) else null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = statusIcon,
                                            contentDescription = null,
                                            tint = if (isSelected) statusAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) statusAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (task.status == TaskStatus.PENDING) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.postponeCurrentTaskToTomorrow { newStart, newEnd ->
                                        startDateTime = newStart
                                        endDateTime = newEnd
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.task_detail_postponed_tomorrow_toast),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EventRepeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.task_action_tomorrow),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    TextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.task_detail_title_placeholder),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        trailingIcon = {
                            VoiceInputButton(
                                prompt = stringResource(R.string.voice_input_prompt_task),
                                onResult = { spoken ->
                                    val parsedVoice = VoiceParser.parseTaskFromVoice(spoken)
                                    if (parsedVoice.description != null) {
                                        title = parsedVoice.title
                                        val existingDesc = description.orEmpty()
                                        description = if (existingDesc.isBlank()) {
                                            parsedVoice.description
                                        } else {
                                            "$existingDesc\n${parsedVoice.description}"
                                        }
                                        parsedVoice.dateTime?.let { dt ->
                                            if (uiState.isNewTask) {
                                                startDateTime = dt
                                                val durationMin = (parsedVoice.durationMinutes ?: 60).toLong()
                                                endDateTime = dt.plusMinutes(durationMin)
                                            }
                                        }
                                        if (parsedVoice.priority == Priority.HIGH) {
                                            priority = Priority.HIGH
                                        }
                                    } else {
                                        title = if (title.isBlank()) parsedVoice.title else "$title $spoken"
                                    }
                                }
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    TextField(
                        value = description ?: "",
                        onValueChange = { description = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.task_detail_description_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        trailingIcon = {
                            VoiceInputButton(
                                prompt = stringResource(R.string.voice_input_prompt_note),
                                onResult = { spoken ->
                                    val current = description.orEmpty()
                                    description = if (current.isBlank()) spoken else "$current $spoken"
                                }
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        minLines = 2,
                        maxLines = 8,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )

                    DetectedLinksBar(
                        sourceText = listOfNotNull(title, description).joinToString("\n")
                    )
                }

                // 2. SUBTASKS / STEPS CARD
                val subtaskProgress = SubtasksHelper.progress(subtasks)
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.task_detail_subtasks_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (subtaskProgress.hasItems) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (subtaskProgress.completed == subtaskProgress.total) {
                                    CompletedColor.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.task_detail_subtasks_progress,
                                        subtaskProgress.completed,
                                        subtaskProgress.total
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (subtaskProgress.completed == subtaskProgress.total) {
                                        CompletedColor
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (subtaskProgress.hasItems) {
                        LinearProgressIndicator(
                            progress = { subtaskProgress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (subtaskProgress.completed == subtaskProgress.total) CompletedColor else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }

                    subtasks.forEachIndexed { index, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (step.isChecked) CompletedColor else Color.Transparent)
                                    .border(
                                        width = 1.8.dp,
                                        color = if (step.isChecked) CompletedColor else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        subtasks[index] = step.copy(isChecked = !step.isChecked)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (step.isChecked) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            TextField(
                                value = step.text,
                                onValueChange = { updatedText -> subtasks[index] = step.copy(text = updatedText) },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (step.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (step.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                ),
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { subtasks.removeAt(index) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(R.string.delete_item),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Inline add step row
                    val addSubtaskAction: () -> Unit = {
                        val trimmed = newSubtaskText.trim()
                        if (trimmed.isNotEmpty()) {
                            subtasks.add(ChecklistItem(UUID.randomUUID().toString(), trimmed, false))
                            newSubtaskText = ""
                        }
                    }
                    OutlinedTextField(
                        value = newSubtaskText,
                        onValueChange = { newSubtaskText = it },
                        placeholder = { Text(stringResource(R.string.task_detail_subtasks_add_placeholder)) },
                        leadingIcon = {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (newSubtaskText.isNotBlank()) {
                                    IconButton(onClick = addSubtaskAction) {
                                        Icon(Icons.Default.Check, contentDescription = stringResource(R.string.add))
                                    }
                                }
                                VoiceInputButton(
                                    prompt = stringResource(R.string.task_detail_subtasks_add_placeholder),
                                    onResult = { spoken ->
                                        val clean = spoken.trim()
                                        if (clean.isNotEmpty()) {
                                            subtasks.add(ChecklistItem(UUID.randomUUID().toString(), clean, false))
                                        }
                                    }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { addSubtaskAction() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 3. VISUAL SCHEDULE & DURATION CARD (Structured-style)
                SectionCard {
                    SectionHeader(
                        icon = Icons.Default.Schedule,
                        title = stringResource(R.string.task_detail_schedule_section)
                    )

                    // Quick Date Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = activeDate == today,
                                onClick = { shiftToDate(today) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(R.string.quick_add_today)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeDate == tomorrow,
                                onClick = { shiftToDate(tomorrow) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(R.string.quick_add_tomorrow)) }
                            )
                        }
                        item {
                            val isCustomDate = activeDate != today && activeDate != tomorrow
                            FilterChip(
                                selected = isCustomDate,
                                onClick = { showStartDatePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(
                                        if (isCustomDate) activeDate.format(dateFormatter)
                                        else stringResource(R.string.quick_add_pick_date)
                                    )
                                }
                            )
                        }
                    }

                    // Side-by-side Start & End Time interactive pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimeSlotPill(
                            label = stringResource(R.string.task_detail_time_start),
                            timeText = startDateTime?.format(timeFormatter) ?: "--:--",
                            dateText = startDateTime?.format(dateFormatter) ?: "",
                            onClick = { showStartTimePicker = true },
                            modifier = Modifier.weight(1f)
                        )
                        TimeSlotPill(
                            label = stringResource(R.string.task_detail_time_end),
                            timeText = endDateTime?.format(timeFormatter) ?: "--:--",
                            dateText = endDateTime?.format(dateFormatter) ?: "",
                            onClick = { showEndTimePicker = true },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Quick Duration Chips
                    val durations = listOf(
                        30 to R.string.quick_add_duration_30m,
                        60 to R.string.quick_add_duration_1h,
                        90 to R.string.quick_add_duration_90m,
                        120 to R.string.quick_add_duration_2h
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(durations) { (mins, labelRes) ->
                            FilterChip(
                                selected = activeDurationMinutes == mins,
                                onClick = {
                                    val base = startDateTime ?: LocalDateTime.of(activeDate, LocalTime.of(9, 0))
                                    startDateTime = base
                                    endDateTime = base.plusMinutes(mins.toLong())
                                },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }

                // 4. PRIORITY & REMINDER CARD
                SectionCard {
                    SectionHeader(
                        icon = Icons.Default.Flag,
                        title = stringResource(R.string.task_detail_priority_and_reminder_section)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val priorities = listOf(
                            Triple(Priority.LOW, LowPriorityColor, R.string.priority_low),
                            Triple(Priority.MEDIUM, MediumPriorityColor, R.string.priority_medium),
                            Triple(Priority.HIGH, HighPriorityColor, R.string.priority_high)
                        )
                        priorities.forEach { (prio, dotColor, labelRes) ->
                            FilterChip(
                                selected = priority == prio,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    priority = prio
                                },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                contentDescription = null,
                                tint = if (reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.task_detail_label_reminder),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    }

                    AnimatedVisibility(visible = reminderEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val presets = listOf(
                                5 to R.string.task_detail_reminder_5m,
                                15 to R.string.task_detail_reminder_15m,
                                30 to R.string.task_detail_reminder_30m,
                                60 to R.string.task_detail_reminder_1h,
                                1440 to R.string.task_detail_reminder_1d
                            )
                            val currentMins = reminderMinutes.toIntOrNull()
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(presets) { (mins, labelRes) ->
                                    FilterChip(
                                        selected = currentMins == mins,
                                        onClick = { reminderMinutes = mins.toString() },
                                        shape = RoundedCornerShape(10.dp),
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = reminderMinutes,
                                onValueChange = { reminderMinutes = it.filter { ch -> ch.isDigit() } },
                                label = { Text(stringResource(R.string.task_detail_label_reminder_minutes)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(140.dp)
                            )
                        }
                    }
                }

                // 5. ORGANIZATION CARD (Category, #Tags, Google Calendar)
                SectionCard {
                    SectionHeader(
                        icon = Icons.AutoMirrored.Filled.Label,
                        title = stringResource(R.string.task_detail_organization_section)
                    )

                    ExposedDropdownMenuBox(
                        expanded = categoryMenuExpanded,
                        onExpandedChange = { categoryMenuExpanded = !categoryMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCategory?.name ?: stringResource(R.string.category_none),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.task_category)) },
                            leadingIcon = {
                                val cat = selectedCategory
                                if (cat != null) {
                                    CategoryAvatar(
                                        colorHex = cat.color,
                                        iconKey = cat.icon,
                                        size = 26.dp,
                                        iconSize = 15.dp
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryMenuExpanded,
                            onDismissRequest = { categoryMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.category_none)) },
                                leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    selectedCategory = null
                                    categoryMenuExpanded = false
                                }
                            )
                            uiState.categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name) },
                                    leadingIcon = {
                                        CategoryAvatar(
                                            colorHex = category.color,
                                            iconKey = category.icon,
                                            size = 26.dp,
                                            iconSize = 15.dp
                                        )
                                    },
                                    onClick = {
                                        selectedCategory = category
                                        if (uiState.isNewTask) {
                                            category.defaultDurationMinutes?.let { mins ->
                                                startDateTime?.let { start ->
                                                    endDateTime = start.plusMinutes(mins.toLong())
                                                }
                                            }
                                            category.defaultCalendarId?.takeIf { calId ->
                                                uiState.writableCalendars.any { it.id == calId }
                                            }?.let { calId ->
                                                selectedCalendarId = calId
                                            }
                                        }
                                        categoryMenuExpanded = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.category_quick_new_item),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    categoryMenuExpanded = false
                                    showCreateCategorySheet = true
                                }
                            )
                        }
                    }

                    TagEditorSection(
                        selectedTags = selectedTags,
                        suggestedTags = uiState.suggestedTags,
                        onTagsChanged = { selectedTags = it }
                    )

                    if (uiState.writableCalendars.isNotEmpty()) {
                        val selectedCal = uiState.writableCalendars.find { it.id == selectedCalendarId }
                        ExposedDropdownMenuBox(
                            expanded = calendarMenuExpanded,
                            onExpandedChange = { calendarMenuExpanded = !calendarMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedCal?.let { cal ->
                                    if (cal.accountName.isNotBlank() && cal.accountName != cal.displayName) {
                                        "${cal.displayName} (${cal.accountName})"
                                    } else {
                                        cal.displayName
                                    }
                                } ?: stringResource(R.string.calendar_none_option),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.task_calendar_label)) },
                                leadingIcon = {
                                    if (selectedCal != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .background(Color(selectedCal.color), CircleShape)
                                        )
                                    } else {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                },
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().menuAnchor()
                            )
                            ExposedDropdownMenu(
                                expanded = calendarMenuExpanded,
                                onDismissRequest = { calendarMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.calendar_none_option)) },
                                    onClick = {
                                        selectedCalendarId = null
                                        calendarMenuExpanded = false
                                    }
                                )
                                uiState.writableCalendars.forEach { cal ->
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .background(Color(cal.color), CircleShape)
                                            )
                                        },
                                        text = {
                                            Column {
                                                Text(cal.displayName)
                                                if (cal.accountName.isNotBlank() && cal.accountName != cal.displayName) {
                                                    Text(
                                                        text = cal.accountName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedCalendarId = cal.id
                                            calendarMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. RECURRENCE & ATTACHMENT CARD
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Repeat,
                                contentDescription = null,
                                tint = if (isRecurring) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.task_detail_label_repeat),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                    }

                    AnimatedVisibility(visible = isRecurring) {
                        RecurrenceConfig(
                            frequency = frequency,
                            onFrequencyChange = { newFrequency ->
                                frequency = newFrequency
                                if (newFrequency in listOf(RecurrenceFrequency.WEEKLY, RecurrenceFrequency.WEEKLY_DAYS) && weeklyDays.isEmpty()) {
                                    weeklyDays = setOf((startDateTime ?: LocalDateTime.now()).dayOfWeek)
                                }
                                if (newFrequency == RecurrenceFrequency.MONTHLY && monthlyDayOfMonth == null) {
                                    monthlyDayOfMonth = (startDateTime ?: LocalDateTime.now()).dayOfMonth
                                }
                                if (newFrequency !in listOf(RecurrenceFrequency.WEEKLY, RecurrenceFrequency.WEEKLY_DAYS)) {
                                    weeklyDays = emptySet()
                                }
                            },
                            interval = interval,
                            onIntervalChange = { interval = it.filter { ch -> ch.isDigit() }.ifBlank { "1" } },
                            weeklyDays = weeklyDays,
                            onWeeklyDayToggle = { day ->
                                weeklyDays = if (weeklyDays.contains(day)) weeklyDays - day else weeklyDays + day
                            },
                            monthlyDayOfMonth = monthlyDayOfMonth,
                            onMonthlyDayChange = { monthlyDayOfMonth = it },
                            repeatEndType = repeatEndType,
                            onRepeatEndTypeChange = { repeatEndType = it },
                            repeatEndDate = repeatEndDate,
                            onRepeatEndDateClick = {
                                repeatEndType = RepeatEndType.END_DATE
                                showRepeatEndDatePicker = true
                            },
                            repeatOccurrenceCount = repeatOccurrenceCount,
                            onRepeatOccurrenceCountChange = { repeatOccurrenceCount = it.filter { ch -> ch.isDigit() } },
                            previewOccurrences = previewOccurrences
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.task_attached_file),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row {
                            if (attachedFileName != null) {
                                IconButton(onClick = {
                                    attachedFileName?.let { fileName -> viewModel.getFile(fileName)?.delete() }
                                    attachedFileName = null
                                    attachedFileDisplayName = null
                                }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.task_delete_file))
                                }
                            }
                            FilledTonalIconButton(
                                onClick = { filePickerLauncher.launch("*/*") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.AttachFile,
                                    contentDescription = stringResource(R.string.task_attach_file),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (attachedFileName != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                            onClick = {
                                try {
                                    val file = viewModel.getFile(attachedFileName!!)
                                    if (file != null && file.exists()) {
                                        val uri = viewModel.getFileUri(attachedFileName!!)
                                        if (uri != null) {
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, context.getString(R.string.task_open_file)))
                                        } else {
                                            Toast.makeText(context, context.getString(R.string.task_file_not_found), Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.task_file_not_found), Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, context.getString(R.string.task_file_open_error, e.message ?: ""), Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attachedFileDisplayName ?: stringResource(R.string.file_default_name),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.task_click_to_open),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showCreateCategorySheet) {
        CategoryEditorBottomSheet(
            category = null,
            defaultForTasks = true,
            defaultForNotes = true,
            writableCalendars = uiState.writableCalendars,
            showSmartDefaults = true,
            onDismiss = { showCreateCategorySheet = false },
            onSave = { draft ->
                showCreateCategorySheet = false
                viewModel.createQuickCategory(draft) { created ->
                    selectedCategory = created
                    if (uiState.isNewTask) {
                        created.defaultDurationMinutes?.let { mins ->
                            startDateTime?.let { start ->
                                endDateTime = start.plusMinutes(mins.toLong())
                            }
                        }
                        created.defaultCalendarId?.takeIf { calId ->
                            uiState.writableCalendars.any { it.id == calId }
                        }?.let { calId ->
                            selectedCalendarId = calId
                        }
                    }
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.task_detail_delete_confirm_title)) },
            text = { Text(stringResource(R.string.task_detail_delete_confirm_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCurrentTask { navController.popBackStack() }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissExactAlarmPermissionDialog() },
            title = { Text(stringResource(R.string.task_detail_permission_title)) },
            text = { Text(stringResource(R.string.task_detail_permission_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        context.startActivity(intent)
                        viewModel.dismissExactAlarmPermissionDialog()
                    }
                ) {
                    Text(stringResource(R.string.task_detail_permission_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissExactAlarmPermissionDialog() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showStartDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showStartDatePicker = false
                    startDatePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                        shiftToDate(pickedDate)
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { showStartDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = startDatePickerState)
            }
        }
    }

    if (showStartTimePicker) {
        val initialTime = remember(showStartTimePicker) {
            startDateTime?.toLocalTime() ?: LocalTime.now().plusHours(1).truncatedTo(ChronoUnit.HOURS)
        }
        var tempTime by remember(initialTime) { mutableStateOf(initialTime) }

        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text(stringResource(R.string.task_detail_time_start)) },
            text = { SpinnerTimePicker(initialTime = initialTime, onTimeSelected = { tempTime = it }) },
            confirmButton = {
                TextButton(onClick = {
                    showStartTimePicker = false
                    val durMins = activeDurationMinutes?.toLong() ?: 60L
                    val newStart = LocalDateTime.of(activeDate, tempTime)
                    startDateTime = newStart
                    endDateTime = newStart.plusMinutes(durMins)
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { showStartTimePicker = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showEndDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showEndDatePicker = false
                    showEndTimePicker = true
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { showEndDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = endDatePickerState)
            }
        }
    }

    if (showEndTimePicker) {
        val initialTime = remember(showEndTimePicker) {
            endDateTime?.toLocalTime() ?: (startDateTime ?: LocalDateTime.now()).plusHours(1).toLocalTime().truncatedTo(ChronoUnit.HOURS)
        }
        var tempTime by remember(initialTime) { mutableStateOf(initialTime) }

        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text(stringResource(R.string.task_detail_time_end)) },
            text = { SpinnerTimePicker(initialTime = initialTime, onTimeSelected = { tempTime = it }) },
            confirmButton = {
                TextButton(onClick = {
                    showEndTimePicker = false
                    val baseDate = endDateTime?.toLocalDate() ?: activeDate
                    var potentialEnd = LocalDateTime.of(baseDate, tempTime)
                    if (startDateTime != null && !potentialEnd.isAfter(startDateTime)) {
                        potentialEnd = startDateTime!!.plusHours(1)
                    }
                    endDateTime = potentialEnd
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { showEndTimePicker = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showRepeatEndDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showRepeatEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showRepeatEndDatePicker = false
                    repeatEndDatePickerState.selectedDateMillis?.let {
                        repeatEndDate = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { showRepeatEndDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = repeatEndDatePickerState)
            }
        }
    }

    if (showScopeDialog) {
        val allowSeriesScope = scopeDialogState?.allowSeriesScope == true
        AlertDialog(
            onDismissRequest = {
                showScopeDialog = false
                viewModel.dismissRecurrenceScopeDialog()
            },
            title = { Text(stringResource(R.string.task_detail_apply_changes_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showScopeDialog = false
                        viewModel.onRecurrenceScopeSelected(RecurrenceScope.THIS)
                    }) {
                        Text(stringResource(R.string.task_detail_apply_this))
                    }
                    TextButton(
                        onClick = {
                            showScopeDialog = false
                            viewModel.onRecurrenceScopeSelected(RecurrenceScope.THIS_AND_FUTURE)
                        },
                        enabled = allowSeriesScope
                    ) {
                        Text(stringResource(R.string.task_detail_apply_future))
                    }
                    TextButton(
                        onClick = {
                            showScopeDialog = false
                            viewModel.onRecurrenceScopeSelected(RecurrenceScope.ENTIRE_SERIES)
                        },
                        enabled = allowSeriesScope
                    ) {
                        Text(stringResource(R.string.task_detail_apply_series))
                    }
                    if (!allowSeriesScope) {
                        Text(
                            text = stringResource(R.string.task_detail_apply_future_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showScopeDialog = false
                    viewModel.dismissRecurrenceScopeDialog()
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TimeSlotPill(
    label: String,
    timeText: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = timeText,
                style = TabularTimeTextStyle.copy(
                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (dateText.isNotEmpty()) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun PriorityIcon(priority: Priority, onClick: () -> Unit) {
    val color = when (priority) {
        Priority.HIGH -> HighPriorityColor
        Priority.MEDIUM -> MediumPriorityColor
        Priority.LOW -> LowPriorityColor
    }
    IconButton(onClick = onClick) {
        Icon(
            Icons.Default.Star,
            contentDescription = stringResource(R.string.task_priority),
            tint = if (priority == Priority.LOW) color.copy(alpha = 0.4f) else color
        )
    }
}

private enum class RepeatEndType {
    NEVER, END_DATE, COUNT
}

private fun buildRecurrenceRule(
    isRecurring: Boolean,
    frequency: RecurrenceFrequency,
    interval: Int,
    weeklyDays: Set<DayOfWeek>,
    monthlyDayOfMonth: Int?,
    repeatEndType: RepeatEndType,
    repeatEndDate: LocalDate?,
    repeatOccurrenceCount: Int?
): RecurrenceRule? {
    if (!isRecurring) return null
    val endDate = when (repeatEndType) {
        RepeatEndType.END_DATE -> repeatEndDate
        else -> null
    }
    val occurrences = when (repeatEndType) {
        RepeatEndType.COUNT -> repeatOccurrenceCount?.takeIf { it > 0 }
        else -> null
    }
    return RecurrenceRule(
        frequency = frequency,
        interval = interval.coerceAtLeast(1),
        daysOfWeek = weeklyDays,
        dayOfMonth = monthlyDayOfMonth,
        endDate = endDate,
        occurrenceCount = occurrences
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecurrenceConfig(
    frequency: RecurrenceFrequency,
    onFrequencyChange: (RecurrenceFrequency) -> Unit,
    interval: String,
    onIntervalChange: (String) -> Unit,
    weeklyDays: Set<DayOfWeek>,
    onWeeklyDayToggle: (DayOfWeek) -> Unit,
    monthlyDayOfMonth: Int?,
    onMonthlyDayChange: (Int?) -> Unit,
    repeatEndType: RepeatEndType,
    onRepeatEndTypeChange: (RepeatEndType) -> Unit,
    repeatEndDate: LocalDate?,
    onRepeatEndDateClick: () -> Unit,
    repeatOccurrenceCount: String,
    onRepeatOccurrenceCountChange: (String) -> Unit,
    previewOccurrences: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.task_detail_recurrence_params), style = MaterialTheme.typography.titleSmall)
        FrequencySelector(frequency = frequency, onFrequencyChange = onFrequencyChange)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = interval,
                onValueChange = onIntervalChange,
                label = { Text(stringResource(R.string.task_detail_recurrence_interval)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(120.dp)
            )
            Text(stringResource(R.string.task_detail_label_interval_unit))
        }

        when (frequency) {
            RecurrenceFrequency.WEEKLY, RecurrenceFrequency.WEEKLY_DAYS -> WeeklyDaySelector(
                selectedDays = weeklyDays,
                onToggle = onWeeklyDayToggle
            )
            RecurrenceFrequency.MONTHLY -> MonthlyDaySelector(
                dayOfMonth = monthlyDayOfMonth,
                onDayChange = onMonthlyDayChange
            )
            else -> Unit
        }

        RepeatEndSection(
            repeatEndType = repeatEndType,
            onRepeatEndTypeChange = onRepeatEndTypeChange,
            repeatEndDate = repeatEndDate,
            onRepeatEndDateClick = onRepeatEndDateClick,
            repeatOccurrenceCount = repeatOccurrenceCount,
            onRepeatOccurrenceCountChange = onRepeatOccurrenceCountChange
        )

        Text(
            text = stringResource(R.string.task_detail_recurrence_preview, previewOccurrences),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrequencySelector(
    frequency: RecurrenceFrequency,
    onFrequencyChange: (RecurrenceFrequency) -> Unit
) {
    val options = listOf(
        RecurrenceFrequency.DAILY to stringResource(R.string.task_detail_frequency_daily),
        RecurrenceFrequency.WEEKLY to stringResource(R.string.task_detail_frequency_weekly),
        RecurrenceFrequency.WEEKLY_DAYS to stringResource(R.string.task_detail_frequency_weekly_days),
        RecurrenceFrequency.MONTHLY to stringResource(R.string.task_detail_frequency_monthly)
    )
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = options.first { it.first == frequency }.second,
            onValueChange = {},
            readOnly = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            label = { Text(stringResource(R.string.task_detail_label_frequency)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onFrequencyChange(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyDaySelector(
    selectedDays: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.task_days_of_week), style = MaterialTheme.typography.labelLarge)
        val ordered = listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ordered.forEach { day ->
                val label = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                FilterChip(
                    selected = selectedDays.contains(day),
                    onClick = { onToggle(day) },
                    shape = RoundedCornerShape(10.dp),
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun MonthlyDaySelector(
    dayOfMonth: Int?,
    onDayChange: (Int?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.task_detail_recurrence_day_of_month))
        OutlinedTextField(
            value = dayOfMonth?.toString() ?: "",
            onValueChange = { value ->
                val filtered = value.filter { it.isDigit() }
                val number = filtered.takeIf { it.isNotBlank() }?.toInt()
                onDayChange(number?.coerceIn(1, 31))
            },
            label = { Text(stringResource(R.string.task_detail_recurrence_day)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(120.dp)
        )
    }
}

@Composable
private fun RepeatEndSection(
    repeatEndType: RepeatEndType,
    onRepeatEndTypeChange: (RepeatEndType) -> Unit,
    repeatEndDate: LocalDate?,
    onRepeatEndDateClick: () -> Unit,
    repeatOccurrenceCount: String,
    onRepeatOccurrenceCountChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.task_detail_recurrence_ends), style = MaterialTheme.typography.bodyMedium)
        RepeatEndRadio(
            label = stringResource(R.string.task_detail_recurrence_never),
            selected = repeatEndType == RepeatEndType.NEVER,
            onClick = { onRepeatEndTypeChange(RepeatEndType.NEVER) }
        )
        RepeatEndRadio(
            label = stringResource(R.string.task_detail_recurrence_end_date),
            selected = repeatEndType == RepeatEndType.END_DATE,
            onClick = { onRepeatEndTypeChange(RepeatEndType.END_DATE) }
        )
        if (repeatEndType == RepeatEndType.END_DATE) {
            TextButton(onClick = onRepeatEndDateClick) {
                Icon(Icons.Default.CalendarToday, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(repeatEndDate?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) ?: stringResource(R.string.select_date))
            }
        }
        RepeatEndRadio(
            label = stringResource(R.string.task_detail_recurrence_count),
            selected = repeatEndType == RepeatEndType.COUNT,
            onClick = { onRepeatEndTypeChange(RepeatEndType.COUNT) }
        )
        if (repeatEndType == RepeatEndType.COUNT) {
            OutlinedTextField(
                value = repeatOccurrenceCount,
                onValueChange = onRepeatOccurrenceCountChange,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(stringResource(R.string.task_detail_recurrence_count_label)) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(180.dp)
            )
        }
    }
}

@Composable
private fun RepeatEndRadio(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}
