package com.dailyflow.app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.CalendarSyncHelper
import com.dailyflow.app.calendar.CalendarSyncSettings
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.NoteRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.export.TextExportManager
import com.dailyflow.app.focus.FocusSessionState
import com.dailyflow.app.focus.FocusTimerManager
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.components.CategoryDraft
import com.dailyflow.app.util.QuickAddDraftHolder
import com.dailyflow.app.util.QuickAddNoteDraft
import com.dailyflow.app.util.QuickAddTaskDraft
import com.dailyflow.app.util.ScheduleShiftHelper
import com.dailyflow.app.util.TagParser
import com.dailyflow.app.util.TaskPostponeHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val noteRepository: NoteRepository,
    private val categoryRepository: CategoryRepository,
    private val exportManager: TextExportManager,
    private val focusTimerManager: FocusTimerManager,
    private val settingsManager: SettingsManager,
    private val deviceCalendarRepository: DeviceCalendarRepository,
    private val quickAddDraftHolder: QuickAddDraftHolder
) : ViewModel() {

    fun stageTaskDraft(draft: QuickAddTaskDraft) {
        quickAddDraftHolder.setTaskDraft(draft)
    }

    fun stageNoteDraft(draft: QuickAddNoteDraft) {
        quickAddDraftHolder.setNoteDraft(draft)
    }

    private val _calendarRefreshTick = MutableStateFlow(0)

    val focusState: StateFlow<FocusSessionState> = focusTimerManager.state

    val calendarSyncSettings: StateFlow<CalendarSyncSettings> = settingsManager.calendarSyncSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CalendarSyncSettings()
        )

    val writableCalendars: StateFlow<List<DeviceCalendar>> = combine(
        calendarSyncSettings,
        _calendarRefreshTick
    ) { settings, _ -> settings }
        .map { settings ->
            if (settings.isEnabled && deviceCalendarRepository.hasWritePermission()) {
                deviceCalendarRepository.getDeviceCalendars().filter { it.isWritable }
            } else {
                emptyList()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun refreshCalendarEvents() {
        _calendarRefreshTick.value = _calendarRefreshTick.value + 1
    }

    val defaultReminderMinutes: StateFlow<Int> = settingsManager.defaultReminderMinutes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 60
        )

    fun toggleFocusPlayPause() {
        focusTimerManager.togglePlayPause()
    }

    fun startFocusImmediately(task: Task) {
        val category = categories.value.find { it.id == task.categoryId }
        focusTimerManager.prepareTask(task, category)
        focusTimerManager.startOrResume()
    }

    fun rescheduleTaskToTomorrow(task: Task) {
        viewModelScope.launch {
            val moved = TaskPostponeHelper.moveToTomorrow(task)
            taskRepository.updateTask(moved)
            refreshCalendarEvents()
        }
    }

    fun restoreTask(previousTask: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(previousTask.copy(updatedAt = LocalDateTime.now()))
            refreshCalendarEvents()
        }
    }

    fun quickAddTask(
        title: String,
        description: String? = null,
        startDateTime: LocalDateTime,
        endDateTime: LocalDateTime,
        categoryId: String?,
        priority: Priority,
        reminderEnabled: Boolean,
        reminderMinutes: Int?,
        externalCalendarId: Long? = null,
        tags: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val newTask = Task(
                id = UUID.randomUUID().toString(),
                title = title,
                description = description?.takeIf { it.isNotBlank() },
                categoryId = categoryId,
                startDateTime = startDateTime,
                endDateTime = endDateTime,
                reminderEnabled = reminderEnabled,
                reminderMinutes = if (reminderEnabled) reminderMinutes else null,
                priority = priority,
                status = TaskStatus.PENDING,
                externalCalendarId = externalCalendarId,
                tags = TagParser.mergeTags(tags),
                createdAt = now,
                updatedAt = now
            )
            taskRepository.insertTask(newTask)
            refreshCalendarEvents()
        }
    }

    fun quickAddNote(
        title: String,
        content: String,
        categoryId: String?,
        dateTime: LocalDateTime?,
        isChecklist: Boolean,
        tags: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val items = if (isChecklist) {
                content.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { ChecklistItem(UUID.randomUUID().toString(), it, false) }
            } else {
                null
            }
            val newNote = Note(
                id = UUID.randomUUID().toString(),
                title = title,
                content = if (isChecklist) "" else content,
                categoryId = categoryId,
                dateTime = dateTime,
                isChecklist = isChecklist,
                checklistItems = items,
                tags = TagParser.mergeTags(tags),
                createdAt = now,
                updatedAt = now
            )
            noteRepository.insertNote(newNote)
        }
    }

    fun createQuickCategory(
        draft: CategoryDraft,
        onCreated: (Category) -> Unit
    ) {
        viewModelScope.launch {
            val created = categoryRepository.createQuickCategory(
                name = draft.name,
                color = draft.color,
                icon = draft.icon,
                forTasks = draft.forTasks,
                forNotes = draft.forNotes,
                defaultCalendarId = draft.defaultCalendarId,
                defaultDurationMinutes = draft.defaultDurationMinutes,
                keywords = draft.keywords
            )
            onCreated(created)
        }
    }

    private val _selectedDate = MutableStateFlow(LocalDateTime.now())
    val selectedDate: StateFlow<LocalDateTime> = _selectedDate.asStateFlow()

    private val _visibleMonth = MutableStateFlow(YearMonth.now())
    val visibleMonth: StateFlow<YearMonth> = _visibleMonth.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                val now = LocalDateTime.now()
                val currentSelected = _selectedDate.value
                if (currentSelected.toLocalDate() == now.toLocalDate()) {
                    _selectedDate.value = now
                }
            }
        }
    }

    val allActiveTasks: StateFlow<List<Task>> = taskRepository.getAllActiveTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val suggestedTags: StateFlow<List<String>> = combine(
        taskRepository.getAllTasksSortedByDate(),
        noteRepository.getAllNotes()
    ) { tasks, notes ->
        TagParser.collectSuggestions(tasks.map { it.tags } + notes.map { it.tags })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tasksForSelectedDate: StateFlow<List<Task>> = selectedDate
        .map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { date ->
            taskRepository.getTasksForDateRange(date.atStartOfDay(), date.plusDays(1).atStartOfDay())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val externalEventsForSelectedDate: StateFlow<List<ExternalCalendarEvent>> = combine(
        selectedDate.map { it.toLocalDate() }.distinctUntilChanged(),
        calendarSyncSettings,
        tasksForSelectedDate,
        _calendarRefreshTick
    ) { date, settings, tasks, _ ->
        Triple(date, settings, tasks)
    }
        .map { (date, settings, tasks) ->
            if (!settings.isEnabled || settings.selectedCalendarIds.isEmpty()) {
                emptyList()
            } else {
                val raw = deviceCalendarRepository.getEventsForDateRange(
                    start = date.atStartOfDay(),
                    end = date.plusDays(1).atStartOfDay(),
                    calendarIds = settings.selectedCalendarIds
                )
                CalendarSyncHelper.filterVisibleExternalEvents(raw, tasks)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val weekTaskDates: StateFlow<Set<LocalDate>> = selectedDate
        .map { it.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .distinctUntilChanged()
        .flatMapLatest { weekStart ->
            taskRepository.getTasksForDateRange(
                weekStart.atStartOfDay(),
                weekStart.plusDays(7).atStartOfDay()
            ).map { weekTasks ->
                weekTasks
                    .filter { it.status != TaskStatus.CANCELLED }
                    .mapNotNull { it.startDateTime?.toLocalDate() }
                    .toSet()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val notesForSelectedDate: StateFlow<List<Note>> = selectedDate
        .map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { date ->
            noteRepository.getNotesForDate(date.atStartOfDay())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val monthTasks: StateFlow<List<Task>> = visibleMonth
        .flatMapLatest { ym ->
            taskRepository.getTasksForDateRange(
                ym.atDay(1).atStartOfDay(),
                ym.plusMonths(1).atDay(1).atStartOfDay()
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val monthNotes: StateFlow<List<Note>> = combine(
        visibleMonth,
        noteRepository.getAllNotes()
    ) { ym, allNotes ->
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        allNotes.filter { note ->
            val date = note.dateTime?.toLocalDate()
            date != null && !date.isBefore(start) && !date.isAfter(end)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val overdueTasks: StateFlow<List<Task>> = taskRepository.getOverdueTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val groupedOverdueTasks: StateFlow<Map<LocalDate, List<Task>>> = taskRepository.getOverdueTasks()
        .map { tasks ->
            tasks
                .groupBy { it.endDateTime?.toLocalDate() ?: LocalDate.MIN }
                .toSortedMap(compareByDescending { it })
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val categories: StateFlow<List<Category>> = categoryRepository.getAllCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val dailyProgress: StateFlow<Float> = tasksForSelectedDate
        .map { tasks ->
            val relevant = tasks.filter { it.status != TaskStatus.CANCELLED }
            if (relevant.isEmpty()) 0f
            else relevant.count { it.status == TaskStatus.COMPLETED }.toFloat() / relevant.size.toFloat()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0f
        )

    private val _recurringActionDialog = MutableSharedFlow<RecurringActionDialogState>()
    val recurringActionDialog: SharedFlow<RecurringActionDialogState> = _recurringActionDialog.asSharedFlow()

    private var pendingRecurringAction: PendingRecurringAction? = null

    fun addTask(
        title: String,
        description: String?,
        categoryId: String,
        startDateTime: LocalDateTime?,
        endDateTime: LocalDateTime?,
        reminderEnabled: Boolean,
        reminderMinutes: Int?,
        priority: Priority
    ) {
        viewModelScope.launch {
            Log.d("HomeViewModel", "Adding task: $title")
            val newTask = Task(
                id = UUID.randomUUID().toString(),
                title = title,
                description = description,
                startDateTime = startDateTime ?: _selectedDate.value,
                endDateTime = endDateTime,
                categoryId = categoryId,
                reminderEnabled = reminderEnabled,
                reminderMinutes = reminderMinutes,
                priority = priority
            )
            taskRepository.insertTask(newTask)
        }
    }

    fun updateSelectedDate(date: LocalDateTime) {
        _selectedDate.value = date
        _visibleMonth.value = YearMonth.from(date.toLocalDate())
    }

    fun selectToday() {
        val now = LocalDateTime.now()
        _selectedDate.value = now
        _visibleMonth.value = YearMonth.from(now.toLocalDate())
    }

    fun selectPreviousMonth() {
        _visibleMonth.value = _visibleMonth.value.minusMonths(1)
    }

    fun selectNextMonth() {
        _visibleMonth.value = _visibleMonth.value.plusMonths(1)
    }

    fun selectMonth(yearMonth: YearMonth) {
        _visibleMonth.value = yearMonth
    }

    fun selectNextDay() {
        _selectedDate.value = _selectedDate.value.plusDays(1)
    }

    fun selectPreviousDay() {
        _selectedDate.value = _selectedDate.value.minusDays(1)
    }

    fun selectNextWeek() {
        _selectedDate.value = _selectedDate.value.plusWeeks(1)
    }

    fun selectPreviousWeek() {
        _selectedDate.value = _selectedDate.value.minusWeeks(1)
    }

    suspend fun shiftScheduleFromTask(taskId: String, shiftMinutes: Long = 15L): Int {
        val currentTasks = tasksForSelectedDate.value
        val shifted = ScheduleShiftHelper.computeScheduleShift(
            tasks = currentTasks,
            anchorTaskId = taskId,
            shiftMinutes = shiftMinutes
        )
        shifted.forEach { taskRepository.updateTask(it) }
        return shifted.size
    }

    fun toggleTaskCompletion(taskId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            val status = if (isCompleted) TaskStatus.COMPLETED else TaskStatus.PENDING
            taskRepository.updateTaskStatus(taskId, status)
        }
    }

    fun cycleTaskStatus(taskId: String, currentStatus: TaskStatus) {
        viewModelScope.launch {
            val nextStatus = when (currentStatus) {
                TaskStatus.PENDING -> TaskStatus.COMPLETED
                TaskStatus.COMPLETED -> TaskStatus.CANCELLED
                TaskStatus.CANCELLED -> TaskStatus.PENDING
            }
            taskRepository.updateTaskStatus(taskId, nextStatus)
        }
    }

    fun toggleNoteCompletion(noteId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            noteRepository.updateNoteCompletion(noteId, isCompleted)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val task = taskRepository.getTaskById(taskId) ?: return@launch
            if (task.seriesId.isNullOrBlank()) {
                taskRepository.deleteTask(task)
            } else {
                pendingRecurringAction = PendingRecurringAction(task, RecurringActionType.DELETE)
                _recurringActionDialog.emit(RecurringActionDialogState(task, RecurringActionType.DELETE))
            }
        }
    }

    fun cancelTask(taskId: String) {
        viewModelScope.launch {
            val task = taskRepository.getTaskById(taskId) ?: return@launch
            if (task.seriesId.isNullOrBlank()) {
                taskRepository.updateTaskStatus(taskId, TaskStatus.CANCELLED)
            } else {
                pendingRecurringAction = PendingRecurringAction(task, RecurringActionType.CANCEL)
                _recurringActionDialog.emit(RecurringActionDialogState(task, RecurringActionType.CANCEL))
            }
        }
    }

    fun onRecurringActionScopeSelected(scope: RecurrenceScope) {
        val pending = pendingRecurringAction ?: return
        viewModelScope.launch {
            when (pending.actionType) {
                RecurringActionType.DELETE ->
                    taskRepository.deleteRecurringTask(pending.task.id, scope)
                RecurringActionType.CANCEL ->
                    taskRepository.cancelRecurringTask(pending.task.id, scope)
            }
            pendingRecurringAction = null
        }
    }

    fun dismissRecurringActionDialog() {
        pendingRecurringAction = null
    }

    suspend fun exportDailyPlan(date: LocalDate = selectedDate.value.toLocalDate()): String {
        return exportManager.exportDailyPlan(date)
    }
}
