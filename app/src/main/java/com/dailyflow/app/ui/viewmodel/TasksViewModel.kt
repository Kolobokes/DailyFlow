package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.util.TagParser
import com.dailyflow.app.util.TaskPostponeHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    companion object {
        const val UNCATEGORIZED_ID = "__UNCATEGORIZED__"
    }

    enum class StatusFilter { ALL, OVERDUE, COMPLETED, CANCELLED }

    private val _filterDate = MutableStateFlow<LocalDate?>(null)
    val filterDate: StateFlow<LocalDate?> = _filterDate.asStateFlow()

    private val _statusFilter = MutableStateFlow(StatusFilter.ALL)
    val statusFilter: StateFlow<StatusFilter> = _statusFilter.asStateFlow()

    private val _selectedCategoryIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategoryIds: StateFlow<Set<String>> = _selectedCategoryIds.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val allTasks: StateFlow<List<Task>> = taskRepository.getAllTasksSortedByDate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val availableTags: StateFlow<List<String>> = allTasks
        .map { tasks -> TagParser.collectSuggestions(tasks.map { it.tags }, limit = 20) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val groupedTasks: StateFlow<Map<LocalDate, List<Task>>> = combine(
        allTasks,
        filterDate,
        statusFilter,
        selectedCategoryIds,
        selectedTag
    ) { tasks, date, statusFilter, catIds, tag ->
        val now = java.time.LocalDateTime.now()
        val filteredByStatus = when (statusFilter) {
            StatusFilter.ALL -> tasks
            StatusFilter.OVERDUE -> tasks.filter { it.endDateTime?.isBefore(now) == true && it.status == TaskStatus.PENDING }
            StatusFilter.COMPLETED -> tasks.filter { it.status == TaskStatus.COMPLETED }
            StatusFilter.CANCELLED -> tasks.filter { it.status == TaskStatus.CANCELLED }
        }
        val filteredTasks = filteredByStatus.filter { task ->
            val matchesDate = date?.let { task.startDateTime?.toLocalDate() == it } ?: true
            val matchesCategory = if (catIds.isEmpty()) {
                true
            } else {
                val isUncat = task.categoryId.isNullOrBlank()
                (isUncat && UNCATEGORIZED_ID in catIds) || (!isUncat && task.categoryId in catIds)
            }
            val matchesTag = if (tag.isNullOrBlank()) {
                true
            } else {
                task.tags.any { it.equals(tag, ignoreCase = true) }
            }
            matchesDate && matchesCategory && matchesTag
        }
        filteredTasks.filter { it.startDateTime != null }
            .groupBy { it.startDateTime!!.toLocalDate() }
            .toSortedMap(compareByDescending { it })
    }.stateIn(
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

    fun setFilterDate(date: LocalDate?) {
        _filterDate.value = date
    }

    fun setStatusFilter(filter: StatusFilter) {
        _statusFilter.value = filter
    }

    fun toggleCategoryFilter(categoryId: String) {
        val current = _selectedCategoryIds.value
        _selectedCategoryIds.value = if (categoryId in current) current - categoryId else current + categoryId
    }

    fun clearCategoryFilter() {
        _selectedCategoryIds.value = emptySet()
    }

    fun toggleTagFilter(tag: String) {
        _selectedTag.value = if (_selectedTag.value.equals(tag, ignoreCase = true)) null else tag
    }

    fun clearTagFilter() {
        _selectedTag.value = null
    }

    private val _recurringActionDialog = MutableSharedFlow<RecurringActionDialogState>()
    val recurringActionDialog: SharedFlow<RecurringActionDialogState> = _recurringActionDialog.asSharedFlow()

    private var pendingRecurringAction: PendingRecurringAction? = null

    fun toggleTaskCompletion(taskId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            val status = if (isCompleted) TaskStatus.COMPLETED else TaskStatus.PENDING
            taskRepository.updateTaskStatus(taskId, status)
        }
    }

    fun rescheduleTaskToTomorrow(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(TaskPostponeHelper.moveToTomorrow(task))
        }
    }

    fun restoreTask(previousTask: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(previousTask.copy(updatedAt = java.time.LocalDateTime.now()))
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
                RecurringActionType.DELETE -> taskRepository.deleteRecurringTask(pending.task.id, scope)
                RecurringActionType.CANCEL -> taskRepository.cancelRecurringTask(pending.task.id, scope)
            }
            pendingRecurringAction = null
        }
    }

    fun dismissRecurringActionDialog() {
        pendingRecurringAction = null
    }
}
