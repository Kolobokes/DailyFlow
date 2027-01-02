package com.dailyflow.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailyflow.app.R
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.ui.theme.HighPriorityColor
import com.dailyflow.app.ui.theme.LowPriorityColor
import com.dailyflow.app.ui.theme.MediumPriorityColor
import com.dailyflow.app.ui.theme.TabularTimeTextStyle
import com.dailyflow.app.util.CategoryMatcher
import com.dailyflow.app.util.FreeSlotFinder
import com.dailyflow.app.util.QuickAddNoteDraft
import com.dailyflow.app.util.QuickAddParser
import com.dailyflow.app.util.QuickAddTaskDraft
import com.dailyflow.app.util.TagParser
import com.dailyflow.app.util.VoiceCommand
import com.dailyflow.app.util.VoiceCommandRouter
import com.dailyflow.app.util.VoiceParser
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class QuickAddMode {
    TASK,
    NOTE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(
    initialDate: LocalDate,
    initialStartTime: LocalTime,
    categories: List<Category>,
    defaultReminderMinutes: Int,
    writableCalendars: List<DeviceCalendar> = emptyList(),
    defaultCalendarId: Long? = null,
    suggestedTags: List<String> = emptyList(),
    existingTasks: List<Task> = emptyList(),
    externalEvents: List<ExternalCalendarEvent> = emptyList(),
    onDismiss: () -> Unit,
    onCreateTask: (
        title: String,
        description: String?,
        startDateTime: LocalDateTime,
        endDateTime: LocalDateTime,
        categoryId: String?,
        priority: Priority,
        reminderEnabled: Boolean,
        reminderMinutes: Int?,
        externalCalendarId: Long?,
        tags: List<String>
    ) -> Unit,
    onCreateNote: (
        title: String,
        content: String,
        categoryId: String?,
        dateTime: LocalDateTime?,
        isChecklist: Boolean,
        tags: List<String>
    ) -> Unit,
    onOpenFullTaskForm: (QuickAddTaskDraft) -> Unit,
    onOpenFullNoteForm: (QuickAddNoteDraft) -> Unit,
    onCreateCategory: ((draft: CategoryDraft, onCreated: (Category) -> Unit) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val today = remember { LocalDate.now() }
    val tomorrow = remember(today) { today.plusDays(1) }

    var mode by remember { mutableStateOf(QuickAddMode.TASK) }
    var rawTitle by remember { mutableStateOf("") }
    var taskDescription by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteIsChecklist by remember { mutableStateOf(false) }
    var noteLinkToDay by remember { mutableStateOf(true) }

    var selectedDate by remember { mutableStateOf(initialDate) }
    var selectedTime by remember { mutableStateOf(initialStartTime) }
    var durationMinutes by remember { mutableIntStateOf(60) }
    var manualDateOverride by remember { mutableStateOf(false) }
    var manualTimeOverride by remember { mutableStateOf(false) }
    var manualDurationOverride by remember { mutableStateOf(false) }
    var ignoreParsing by remember { mutableStateOf(false) }

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var manualCategoryOverride by remember { mutableStateOf(false) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedCalendarId by remember(defaultCalendarId, writableCalendars) {
        mutableStateOf(
            defaultCalendarId?.takeIf { id -> writableCalendars.any { it.id == id } }
        )
    }
    var manualCalendarOverride by remember { mutableStateOf(false) }
    var priority by remember { mutableStateOf(Priority.LOW) }
    var reminderEnabled by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCreateCategorySheet by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }
    var voicePartialText by remember { mutableStateOf("") }

    val filteredCategories = remember(categories, mode) {
        categories.filter { cat ->
            !cat.isArchived && if (mode == QuickAddMode.TASK) cat.forTasks else cat.forNotes
        }
    }

    val parsed = remember(rawTitle, mode, ignoreParsing, today, filteredCategories) {
        if (!ignoreParsing) {
            QuickAddParser.parse(
                input = rawTitle,
                referenceDate = today,
                categories = filteredCategories,
                forTasks = mode == QuickAddMode.TASK
            )
        } else {
            null
        }
    }

    val effectiveCategoryId = if (!manualCategoryOverride && parsed?.detectedCategoryId != null) {
        parsed.detectedCategoryId
    } else {
        selectedCategoryId
    }

    val effectiveCategory = remember(effectiveCategoryId, filteredCategories) {
        filteredCategories.find { it.id == effectiveCategoryId }
    }

    val effectiveDate = if (!manualDateOverride && parsed?.detectedDate != null) {
        parsed.detectedDate
    } else {
        selectedDate
    }

    val effectiveTime = if (!manualTimeOverride && parsed?.detectedTime != null) {
        parsed.detectedTime
    } else {
        selectedTime
    }

    val effectiveDuration = when {
        !manualDurationOverride && parsed?.detectedDurationMinutes != null -> parsed.detectedDurationMinutes
        !manualDurationOverride && effectiveCategory?.defaultDurationMinutes != null -> effectiveCategory.defaultDurationMinutes
        else -> durationMinutes
    }

    val effectiveTags = remember(selectedTags, parsed, ignoreParsing) {
        if (!ignoreParsing && parsed != null && parsed.detectedTags.isNotEmpty()) {
            TagParser.mergeTags(selectedTags, parsed.detectedTags)
        } else {
            selectedTags
        }
    }

    val effectiveCalendarId = when {
        !manualCalendarOverride &&
            effectiveCategory?.defaultCalendarId != null &&
            writableCalendars.any { it.id == effectiveCategory.defaultCalendarId } -> {
            effectiveCategory.defaultCalendarId
        }
        else -> selectedCalendarId
    }

    // Recompute earliest free slot automatically when the user switches target date (without overriding manual time)
    LaunchedEffect(selectedDate, manualDateOverride) {
        if (manualDateOverride && !manualTimeOverride) {
            selectedTime = FreeSlotFinder.findNextFreeSlot(
                date = selectedDate,
                existingTasks = existingTasks,
                externalEvents = externalEvents,
                durationMinutes = effectiveDuration,
                now = LocalDateTime.now()
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focusRequester.requestFocus() }
    }

    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }

    val submitAction: () -> Unit = {
        val trimmedTitle = rawTitle.trim()
        if (trimmedTitle.isNotEmpty()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (mode == QuickAddMode.TASK) {
                val finalTitle = if (!ignoreParsing && parsed != null && parsed.hasAnyDetection) {
                    parsed.cleanTitle
                } else {
                    trimmedTitle
                }
                val startDt = LocalDateTime.of(effectiveDate, effectiveTime)
                val endDt = startDt.plusMinutes(effectiveDuration.toLong())
                onCreateTask(
                    finalTitle,
                    taskDescription.trim().takeIf { it.isNotEmpty() },
                    startDt,
                    endDt,
                    effectiveCategoryId,
                    priority,
                    reminderEnabled,
                    if (reminderEnabled) defaultReminderMinutes else null,
                    effectiveCalendarId,
                    effectiveTags
                )
            } else {
                val finalNoteTitle = if (!ignoreParsing && parsed != null && (parsed.matchedCategoryExplicitly || parsed.detectedTags.isNotEmpty())) {
                    parsed.cleanTitle
                } else {
                    trimmedTitle
                }
                onCreateNote(
                    finalNoteTitle,
                    noteContent.trim(),
                    effectiveCategoryId,
                    if (noteLinkToDay) effectiveDate.atStartOfDay() else null,
                    noteIsChecklist,
                    effectiveTags
                )
            }
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher (Task / Note)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == QuickAddMode.TASK,
                    onClick = {
                        mode = QuickAddMode.TASK
                        selectedCategoryId = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.quick_add_tab_task)) }
                )
                SegmentedButton(
                    selected = mode == QuickAddMode.NOTE,
                    onClick = {
                        mode = QuickAddMode.NOTE
                        selectedCategoryId = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.quick_add_tab_note)) }
                )
            }

            // Title input with integrated Voice Input button
            OutlinedTextField(
                value = rawTitle,
                onValueChange = {
                    rawTitle = it
                    if (it.isBlank()) {
                        ignoreParsing = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(
                        text = if (mode == QuickAddMode.TASK) {
                            stringResource(R.string.quick_add_task_placeholder)
                        } else {
                            stringResource(R.string.quick_add_note_placeholder)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    VoiceInputButton(
                        prompt = if (mode == QuickAddMode.TASK) {
                            stringResource(R.string.voice_input_prompt_task)
                        } else {
                            stringResource(R.string.voice_input_prompt_note)
                        },
                        onListeningChanged = { listening ->
                            isVoiceListening = listening
                            if (!listening) voicePartialText = ""
                        },
                        onPartialResult = { partial -> voicePartialText = partial },
                        onResult = { spoken ->
                            voicePartialText = ""
                            val cmd = VoiceCommandRouter.parseCommand(spoken)
                            if (cmd is VoiceCommand.CreateNote) {
                                mode = QuickAddMode.NOTE
                                noteIsChecklist = cmd.isChecklist
                                val catMatch = CategoryMatcher.match(
                                    text = cmd.parsedNote.title,
                                    categories = categories,
                                    forTasks = false,
                                    forNotes = true
                                )
                                val afterCat = if (catMatch.matchedExplicitly) catMatch.cleanedText else cmd.parsedNote.title
                                val tagExtract = TagParser.extract(afterCat)
                                rawTitle = if (tagExtract.tags.isNotEmpty()) tagExtract.cleanedText else afterCat
                                if (tagExtract.tags.isNotEmpty()) {
                                    selectedTags = TagParser.mergeTags(selectedTags, tagExtract.tags)
                                }
                                catMatch.category?.let { cat ->
                                    selectedCategoryId = cat.id
                                    manualCategoryOverride = true
                                }
                                if (cmd.parsedNote.content != cmd.parsedNote.title) {
                                    noteContent = cmd.parsedNote.content
                                }
                                cmd.parsedNote.date?.let { noteDate ->
                                    selectedDate = noteDate
                                    manualDateOverride = true
                                }
                            } else if (mode == QuickAddMode.TASK) {
                                val parsedVoice = VoiceParser.parseTaskFromVoice(spoken)
                                val catMatch = CategoryMatcher.match(
                                    text = parsedVoice.title,
                                    categories = categories,
                                    forTasks = true,
                                    forNotes = false
                                )
                                val afterCat = if (catMatch.matchedExplicitly) catMatch.cleanedText else parsedVoice.title
                                val tagExtract = TagParser.extract(afterCat)
                                rawTitle = if (tagExtract.tags.isNotEmpty()) tagExtract.cleanedText else afterCat
                                if (tagExtract.tags.isNotEmpty()) {
                                    selectedTags = TagParser.mergeTags(selectedTags, tagExtract.tags)
                                }
                                parsedVoice.description?.let { desc ->
                                    taskDescription = desc
                                }
                                ignoreParsing = true
                                catMatch.category?.let { cat ->
                                    selectedCategoryId = cat.id
                                    manualCategoryOverride = true
                                }
                                parsedVoice.dateTime?.let { dt ->
                                    selectedDate = dt.toLocalDate()
                                    selectedTime = dt.toLocalTime()
                                    manualDateOverride = true
                                    manualTimeOverride = true
                                }
                                parsedVoice.durationMinutes?.let { mins ->
                                    durationMinutes = mins
                                    manualDurationOverride = true
                                }
                                if (parsedVoice.priority == Priority.HIGH) {
                                    priority = Priority.HIGH
                                }
                            } else {
                                val parsedNote = VoiceParser.parseNoteFromVoice(spoken)
                                val catMatch = CategoryMatcher.match(
                                    text = parsedNote.title,
                                    categories = categories,
                                    forTasks = false,
                                    forNotes = true
                                )
                                val afterCat = if (catMatch.matchedExplicitly) catMatch.cleanedText else parsedNote.title
                                val tagExtract = TagParser.extract(afterCat)
                                rawTitle = if (tagExtract.tags.isNotEmpty()) tagExtract.cleanedText else afterCat
                                if (tagExtract.tags.isNotEmpty()) {
                                    selectedTags = TagParser.mergeTags(selectedTags, tagExtract.tags)
                                }
                                catMatch.category?.let { cat ->
                                    selectedCategoryId = cat.id
                                    manualCategoryOverride = true
                                }
                                if (parsedNote.content != parsedNote.title) {
                                    noteContent = parsedNote.content
                                }
                                parsedNote.date?.let { noteDate ->
                                    selectedDate = noteDate
                                    manualDateOverride = true
                                }
                            }
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitAction() })
            )

            // Live voice listening preview
            AnimatedVisibility(visible = isVoiceListening) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (voicePartialText.isNotBlank()) {
                                "“$voicePartialText”"
                            } else {
                                stringResource(R.string.voice_input_listening)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Smart parser detection banner
            AnimatedVisibility(
                visible = parsed != null && parsed.hasAnyDetection
            ) {
                parsed?.let { p ->
                    val summaryParts = buildList {
                        if (mode == QuickAddMode.TASK) {
                            p.detectedDate?.let { d ->
                                add(
                                    when (d) {
                                        today -> stringResource(R.string.quick_add_today)
                                        tomorrow -> stringResource(R.string.quick_add_tomorrow)
                                        else -> d.format(shortDateFormatter)
                                    }
                                )
                            }
                            p.detectedTime?.let { t -> add(t.format(timeFormatter)) }
                            p.detectedDurationMinutes?.let { m -> add("${m}м") }
                        }
                        p.detectedCategoryName?.let { catName -> add(catName) }
                        p.detectedTags.forEach { tag -> add("#$tag") }
                    }
                    if (summaryParts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.quick_add_parsed_prefix)} ${summaryParts.joinToString(" · ")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { ignoreParsing = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    }
                }
            }

            if (mode == QuickAddMode.TASK) {
                // Optional description field (appears automatically when dictated or non-empty)
                AnimatedVisibility(visible = taskDescription.isNotBlank()) {
                    OutlinedTextField(
                        value = taskDescription,
                        onValueChange = { taskDescription = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.task_detail_label_description)) },
                        trailingIcon = {
                            VoiceInputButton(
                                prompt = stringResource(R.string.voice_input_prompt_note),
                                onResult = { spoken ->
                                    taskDescription = if (taskDescription.isBlank()) spoken else "$taskDescription $spoken"
                                }
                            )
                        },
                        minLines = 1,
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                }

                // Date chips row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = effectiveDate == today,
                            onClick = {
                                selectedDate = today
                                manualDateOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.quick_add_today)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = effectiveDate == tomorrow,
                            onClick = {
                                selectedDate = tomorrow
                                manualDateOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.quick_add_tomorrow)) }
                        )
                    }
                    if (effectiveDate != today && effectiveDate != tomorrow) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(effectiveDate.format(shortDateFormatter)) }
                            )
                        }
                    }
                    item {
                        AssistChip(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.quick_add_pick_date)) }
                        )
                    }
                }

                // Start Time + Duration chips row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilledTonalButton(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = effectiveTime.format(timeFormatter),
                                style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    val durations = listOf(
                        30 to R.string.quick_add_duration_30m,
                        60 to R.string.quick_add_duration_1h,
                        90 to R.string.quick_add_duration_90m,
                        120 to R.string.quick_add_duration_2h
                    )
                    items(durations) { (mins, labelRes) ->
                        FilterChip(
                            selected = effectiveDuration == mins,
                            onClick = {
                                durationMinutes = mins
                                manualDurationOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }

                // Priority + Reminder row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val (prioColor, prioLabel) = when (priority) {
                        Priority.HIGH -> HighPriorityColor to stringResource(R.string.priority_high)
                        Priority.MEDIUM -> MediumPriorityColor to stringResource(R.string.priority_medium)
                        Priority.LOW -> LowPriorityColor to stringResource(R.string.priority_low)
                    }
                    FilterChip(
                        selected = priority != Priority.LOW,
                        onClick = {
                            priority = when (priority) {
                                Priority.LOW -> Priority.MEDIUM
                                Priority.MEDIUM -> Priority.HIGH
                                Priority.HIGH -> Priority.LOW
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(prioColor)
                            )
                        },
                        label = { Text(prioLabel) }
                    )

                    FilterChip(
                        selected = reminderEnabled,
                        onClick = { reminderEnabled = !reminderEnabled },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = if (reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.quick_add_reminder_chip, defaultReminderMinutes))
                        }
                    )
                }
            } else {
                // Note body + quick flags
                OutlinedTextField(
                    value = noteContent,
                    onValueChange = { noteContent = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.quick_add_note_body_placeholder)) },
                    trailingIcon = {
                        VoiceInputButton(
                            prompt = stringResource(R.string.voice_input_prompt_note),
                            onResult = { spoken ->
                                noteContent = if (noteContent.isBlank()) spoken else "$noteContent\n$spoken"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = noteIsChecklist,
                        onClick = { noteIsChecklist = !noteIsChecklist },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.quick_add_checklist)) }
                    )

                    FilterChip(
                        selected = noteLinkToDay,
                        onClick = { noteLinkToDay = !noteLinkToDay },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (noteLinkToDay) effectiveDate.format(shortDateFormatter)
                                else stringResource(R.string.quick_add_attach_date)
                            )
                        }
                    )
                }
            }

            // Categories row (+ inline quick create)
            if (filteredCategories.isNotEmpty() || onCreateCategory != null) {
                val darkTheme = isAppInDarkTheme()
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(filteredCategories, key = { it.id }) { cat ->
                        val catContentColor = remember(cat.color, darkTheme) {
                            com.dailyflow.app.ui.theme.CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                        }
                        val catContainerColor = remember(cat.color, darkTheme) {
                            com.dailyflow.app.ui.theme.CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                        }
                        val isSelected = effectiveCategoryId == cat.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategoryId = if (isSelected) null else cat.id
                                manualCategoryOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                CategoryIcon(
                                    iconKey = cat.icon,
                                    tint = catContentColor,
                                    size = 16.dp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catContainerColor,
                                selectedLabelColor = catContentColor
                            ),
                            label = { Text(cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                    if (onCreateCategory != null) {
                        item(key = "quick_new_category") {
                            AssistChip(
                                onClick = { showCreateCategorySheet = true },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.category_quick_new_chip)) }
                            )
                        }
                    }
                }
            }

            // Compact #tags row
            TagEditorSection(
                selectedTags = effectiveTags,
                suggestedTags = suggestedTags,
                onTagsChanged = { updated -> selectedTags = updated },
                compact = true
            )

            // Google Calendar placement selector (for Task mode)
            if (mode == QuickAddMode.TASK && writableCalendars.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = effectiveCalendarId == null,
                            onClick = {
                                selectedCalendarId = null
                                manualCalendarOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.EventBusy,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.quick_add_calendar_none)) }
                        )
                    }
                    items(writableCalendars, key = { it.id }) { cal ->
                        val isSelected = effectiveCalendarId == cal.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCalendarId = if (isSelected) null else cal.id
                                manualCalendarOverride = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Footer action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        if (mode == QuickAddMode.TASK) {
                            val trimmedTitle = rawTitle.trim()
                            val finalTitle = if (!ignoreParsing && parsed != null && parsed.hasAnyDetection) {
                                parsed.cleanTitle
                            } else {
                                trimmedTitle
                            }
                            val endTime = effectiveTime.plusMinutes(effectiveDuration.toLong())
                            onOpenFullTaskForm(
                                QuickAddTaskDraft(
                                    title = finalTitle,
                                    description = taskDescription.trim().takeIf { it.isNotEmpty() },
                                    date = effectiveDate,
                                    startTime = effectiveTime,
                                    endTime = endTime,
                                    categoryId = effectiveCategoryId,
                                    priority = priority,
                                    reminderEnabled = reminderEnabled,
                                    reminderMinutes = if (reminderEnabled) defaultReminderMinutes else null,
                                    externalCalendarId = effectiveCalendarId,
                                    tags = effectiveTags
                                )
                            )
                        } else {
                            val trimmedTitle = rawTitle.trim()
                            val finalNoteTitle = if (!ignoreParsing && parsed != null && (parsed.matchedCategoryExplicitly || parsed.detectedTags.isNotEmpty())) {
                                parsed.cleanTitle
                            } else {
                                trimmedTitle
                            }
                            onOpenFullNoteForm(
                                QuickAddNoteDraft(
                                    title = finalNoteTitle,
                                    content = noteContent.trim(),
                                    categoryId = effectiveCategoryId,
                                    dateTime = if (noteLinkToDay) effectiveDate.atStartOfDay() else null,
                                    isChecklist = noteIsChecklist,
                                    tags = effectiveTags
                                )
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.quick_add_more_options))
                }

                Button(
                    onClick = submitAction,
                    enabled = rawTitle.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.quick_add_create),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = effectiveDate
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        manualDateOverride = true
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
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        var tempTime by remember(showTimePicker, effectiveTime) { mutableStateOf(effectiveTime) }
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.task_detail_time_select)) },
            text = {
                SpinnerTimePicker(
                    initialTime = effectiveTime,
                    onTimeSelected = { tempTime = it }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedTime = tempTime
                    manualTimeOverride = true
                    showTimePicker = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showCreateCategorySheet && onCreateCategory != null) {
        CategoryEditorBottomSheet(
            category = null,
            defaultForTasks = mode == QuickAddMode.TASK,
            defaultForNotes = mode == QuickAddMode.NOTE,
            writableCalendars = writableCalendars,
            showSmartDefaults = true,
            onDismiss = { showCreateCategorySheet = false },
            onSave = { draft ->
                showCreateCategorySheet = false
                onCreateCategory(draft) { created ->
                    selectedCategoryId = created.id
                    manualCategoryOverride = true
                }
            }
        )
    }
}
