package com.dailyflow.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.data.model.RecurrenceRule
import com.dailyflow.app.data.model.RecurrenceFrequency
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.data.repository.RecurringUpdateRequest
import com.dailyflow.app.notifications.ReminderScheduler
import com.dailyflow.app.export.TextExportManager
import com.dailyflow.app.util.FileStorageManager
import com.dailyflow.app.util.QuickAddDraftHolder
import com.dailyflow.app.util.QuickAddTaskDraft
import com.dailyflow.app.util.SubtasksHelper
import com.dailyflow.app.util.TagParser
import com.dailyflow.app.util.TaskPostponeHelper
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.components.CategoryDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject

// Состояние экрана
data class TaskDetailUiState(
    val task: Task? = null,
    val categories: List<Category> = emptyList(),
    val isNewTask: Boolean = true,
    val isLoading: Boolean = true,
    val defaultDate: LocalDate? = null,
    val defaultStartTime: LocalTime? = null,
    val defaultEndTime: LocalTime? = null,
    val defaultReminderMinutes: Int = 60,
    val isRecurring: Boolean = false,
    val recurrenceRule: RecurrenceRule? = null,
    val createdOccurrences: Int = 0,
    val writableCalendars: List<DeviceCalendar> = emptyList(),
    val defaultExportCalendarId: Long? = null,
    val suggestedTags: List<String> = emptyList(),
    val initialDraft: QuickAddTaskDraft? = null
)

@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    private val reminderScheduler: ReminderScheduler,
    private val exportManager: TextExportManager,
    private val fileStorageManager: FileStorageManager,
    private val settingsManager: SettingsManager,
    private val deviceCalendarRepository: DeviceCalendarRepository,
    private val quickAddDraftHolder: QuickAddDraftHolder,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val taskId: String? = savedStateHandle.get("taskId")
    private val selectedDate: String? = savedStateHandle.get("selectedDate")
    private val startTime: String? = savedStateHandle.get("startTime")
    private val endTime: String? = savedStateHandle.get("endTime")

    private val _uiState = MutableStateFlow(TaskDetailUiState())
    val uiState: StateFlow<TaskDetailUiState> = _uiState.asStateFlow()

    private val _showExactAlarmPermissionDialog = MutableStateFlow(false)
    val showExactAlarmPermissionDialog: StateFlow<Boolean> = _showExactAlarmPermissionDialog.asStateFlow()

    private val _navigateBack = MutableSharedFlow<Unit>()
    val navigateBack: SharedFlow<Unit> = _navigateBack.asSharedFlow()

    private val _recurrenceScopeDialog = MutableSharedFlow<RecurrenceScopeDialogState>()
    val recurrenceScopeDialog: SharedFlow<RecurrenceScopeDialogState> = _recurrenceScopeDialog.asSharedFlow()

    private var pendingRecurringUpdate: RecurringUpdateRequest? = null

    init {
        viewModelScope.launch {
            val categories = categoryRepository.getTaskCategories().first()
            val allTasks = taskRepository.getAllTasksSortedByDate().first()
            val suggestedTags = TagParser.collectSuggestions(allTasks.map { it.tags })
            val calSync = settingsManager.calendarSyncSettings.first()
            val writableCalendars = if (calSync.isEnabled && deviceCalendarRepository.hasWritePermission()) {
                deviceCalendarRepository.getDeviceCalendars().filter { it.isWritable }
            } else {
                emptyList()
            }
            if (taskId != null) {
                val task = taskRepository.getTaskById(taskId)
                val template = task?.seriesId?.let { taskRepository.getRecurringTemplate(it) }
                _uiState.value = TaskDetailUiState(
                    task = task,
                    categories = categories,
                    isNewTask = false,
                    isLoading = false,
                    isRecurring = task?.seriesId != null,
                    recurrenceRule = template?.recurrenceRule,
                    writableCalendars = writableCalendars,
                    defaultExportCalendarId = calSync.defaultExportCalendarId,
                    suggestedTags = suggestedTags
                )
            } else {
                val draft = quickAddDraftHolder.consumeTaskDraft()
                val defaultDate = draft?.date ?: selectedDate?.let { LocalDate.parse(it) }
                val defaultStartTime = draft?.startTime ?: startTime?.let { LocalTime.parse(it) }
                val defaultEndTime = draft?.endTime ?: endTime?.let { LocalTime.parse(it) }
                val defaultReminderMinutes = settingsManager.defaultReminderMinutes.first()
                _uiState.value = TaskDetailUiState(
                    categories = categories,
                    isNewTask = true,
                    isLoading = false,
                    defaultDate = defaultDate,
                    defaultStartTime = defaultStartTime,
                    defaultEndTime = defaultEndTime,
                    defaultReminderMinutes = defaultReminderMinutes,
                    writableCalendars = writableCalendars,
                    defaultExportCalendarId = calSync.defaultExportCalendarId,
                    suggestedTags = suggestedTags,
                    initialDraft = draft
                )
            }
        }
    }

    suspend fun copyFileToStorage(sourceUri: android.net.Uri, taskId: String): String? {
        return fileStorageManager.copyFileToStorage(sourceUri, taskId)
    }

    fun getFileUri(fileName: String): android.net.Uri? {
        return fileStorageManager.getFileUri(fileName)
    }

    fun getFile(fileName: String): java.io.File? {
        return fileStorageManager.getFile(fileName)
    }

    fun saveTask(
        title: String,
        description: String?,
        categoryId: String?,
        startDateTime: LocalDateTime?,
        endDateTime: LocalDateTime?,
        reminderEnabled: Boolean,
        reminderMinutes: Int?,
        priority: Priority,
        isRecurring: Boolean,
        recurrenceRule: RecurrenceRule?,
        scope: RecurrenceScope? = null,
        attachedFileName: String? = null,
        externalCalendarId: Long? = null,
        tags: List<String> = emptyList(),
        subtasks: List<ChecklistItem> = emptyList()
    ) {
        viewModelScope.launch {
            val needsExactAlarmPermission = reminderEnabled &&
                    startDateTime != null &&
                    reminderMinutes != null &&
                    !reminderScheduler.canScheduleExactAlarms()

            if (needsExactAlarmPermission) {
                _showExactAlarmPermissionDialog.value = true
                return@launch
            }

            if (taskId == null && isRecurring && recurrenceRule != null && startDateTime != null && endDateTime != null) {
                taskRepository.createRecurringSeries(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    startDateTime = startDateTime,
                    endDateTime = endDateTime,
                    reminderEnabled = reminderEnabled,
                    reminderMinutes = reminderMinutes,
                    priority = priority,
                    recurrenceRule = recurrenceRule
                )
                _navigateBack.emit(Unit)
                return@launch
            }

            val finalTaskId = taskId ?: UUID.randomUUID().toString()
            
            // Если есть старый файл и он отличается от нового, удаляем старый
            val oldTask = _uiState.value.task
            if (oldTask != null && oldTask.attachedFileUri != null && oldTask.attachedFileUri != attachedFileName) {
                fileStorageManager.deleteFile(oldTask.attachedFileUri!!)
            }
            
            val cleanSubtasks = SubtasksHelper.sanitize(subtasks).takeIf { it.isNotEmpty() }
            val taskToSave = if (taskId == null) {
                Task(
                    id = finalTaskId,
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    startDateTime = startDateTime,
                    endDateTime = endDateTime,
                    reminderEnabled = reminderEnabled,
                    reminderMinutes = reminderMinutes,
                    priority = priority,
                    attachedFileUri = attachedFileName,
                    externalCalendarId = externalCalendarId,
                    tags = TagParser.mergeTags(tags),
                    subtasks = cleanSubtasks
                )
            } else {
                _uiState.value.task!!.copy(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    startDateTime = startDateTime,
                    endDateTime = endDateTime,
                    reminderEnabled = reminderEnabled,
                    reminderMinutes = reminderMinutes,
                    priority = priority,
                    attachedFileUri = attachedFileName,
                    externalCalendarId = externalCalendarId,
                    tags = TagParser.mergeTags(tags),
                    subtasks = cleanSubtasks
                )
            }

            if (taskId == null) {
                taskRepository.insertTask(taskToSave)
                _navigateBack.emit(Unit)
            } else {
                val existingTask = _uiState.value.task
                if (existingTask?.seriesId != null) {
                    val request = RecurringUpdateRequest(
                        title = title,
                        description = description,
                        categoryId = categoryId,
                        startDateTime = startDateTime,
                        endDateTime = endDateTime,
                        reminderEnabled = reminderEnabled,
                        reminderMinutes = reminderMinutes,
                        priority = priority,
                        recurrenceRule = if (isRecurring) recurrenceRule else null
                    )
                    if (scope == null) {
                        pendingRecurringUpdate = request
                        val allowSeriesScope = existingTask.seriesId != null
                        _recurrenceScopeDialog.emit(
                            RecurrenceScopeDialogState(
                                allowSeriesScope = allowSeriesScope
                            )
                        )
                        return@launch
                    }
                    taskRepository.updateRecurringTask(taskId, request, scope)
                } else {
                    taskRepository.updateTask(taskToSave)
                }
                _navigateBack.emit(Unit)
            }
        }
    }

    fun onRecurrenceScopeSelected(scope: RecurrenceScope) {
        val request = pendingRecurringUpdate ?: return
        val currentTaskId = taskId ?: return
        pendingRecurringUpdate = null
        viewModelScope.launch {
            taskRepository.updateRecurringTask(currentTaskId, request, scope)
            _navigateBack.emit(Unit)
        }
    }

    fun dismissRecurrenceScopeDialog() {
        pendingRecurringUpdate = null
    }

    fun dismissExactAlarmPermissionDialog() {
        _showExactAlarmPermissionDialog.value = false
    }

    suspend fun exportCurrentTask(): String? {
        val id = taskId ?: return null
        return exportManager.exportTask(id)
    }

    fun setTaskStatus(newStatus: TaskStatus) {
        val currentTask = _uiState.value.task ?: return
        if (currentTask.status == newStatus) return
        viewModelScope.launch {
            taskRepository.updateTaskStatus(currentTask.id, newStatus)
            _uiState.value = _uiState.value.copy(
                task = currentTask.copy(status = newStatus, updatedAt = LocalDateTime.now())
            )
        }
    }

    fun postponeCurrentTaskToTomorrow(
        onPostponed: (LocalDateTime, LocalDateTime) -> Unit
    ) {
        val currentTask = _uiState.value.task ?: return
        viewModelScope.launch {
            val updated = TaskPostponeHelper.moveToTomorrow(currentTask)
            taskRepository.updateTask(updated)
            _uiState.value = _uiState.value.copy(task = updated)
            val newStart = updated.startDateTime
            val newEnd = updated.endDateTime
            if (newStart != null && newEnd != null) {
                onPostponed(newStart, newEnd)
            }
        }
    }

    fun cycleTaskStatus() {
        val currentTask = _uiState.value.task ?: return
        viewModelScope.launch {
            val nextStatus = when (currentTask.status) {
                TaskStatus.PENDING -> TaskStatus.COMPLETED
                TaskStatus.COMPLETED -> TaskStatus.CANCELLED
                TaskStatus.CANCELLED -> TaskStatus.PENDING
            }
            taskRepository.updateTaskStatus(currentTask.id, nextStatus)
            // Обновляем локальное состояние
            _uiState.value = _uiState.value.copy(
                task = currentTask.copy(status = nextStatus)
            )
        }
    }

    fun duplicateCurrentTask(copySuffix: String, onDuplicated: (String) -> Unit) {
        val current = _uiState.value.task ?: return
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val newId = UUID.randomUUID().toString()
            val resetSubtasks = current.subtasks
                ?.map { it.copy(id = UUID.randomUUID().toString(), isChecked = false) }
                ?.takeIf { it.isNotEmpty() }
            val duplicate = current.copy(
                id = newId,
                title = "${current.title.trim()} ($copySuffix)",
                status = TaskStatus.PENDING,
                seriesId = null,
                isException = false,
                originalStartDateTime = null,
                sequenceNumber = null,
                externalCalendarEventId = null,
                subtasks = resetSubtasks,
                createdAt = now,
                updatedAt = now
            )
            taskRepository.insertTask(duplicate)
            onDuplicated(newId)
        }
    }

    fun deleteCurrentTask(onDeleted: () -> Unit) {
        val current = _uiState.value.task ?: return
        viewModelScope.launch {
            current.attachedFileUri?.let { fileStorageManager.deleteFile(it) }
            taskRepository.deleteTask(current)
            onDeleted()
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
            val refreshed = categoryRepository.getTaskCategories().first()
            _uiState.value = _uiState.value.copy(categories = refreshed)
            onCreated(created)
        }
    }
}

data class RecurrenceScopeDialogState(
    val allowSeriesScope: Boolean
)