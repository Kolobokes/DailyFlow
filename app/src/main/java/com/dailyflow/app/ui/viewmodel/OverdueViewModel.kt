package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.util.FilterStateHelper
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
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class OverdueViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _filterDate = MutableStateFlow<LocalDate?>(null)
    val filterDate: StateFlow<LocalDate?> = _filterDate.asStateFlow()

    private val _selectedCategoryIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategoryIds: StateFlow<Set<String>> = _selectedCategoryIds.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val overdueTasks: StateFlow<List<Task>> = taskRepository.getOverdueTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val availableTags: StateFlow<List<String>> = overdueTasks
        .map { tasks -> TagParser.collectSuggestions(tasks.map { it.tags }, limit = 16) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val groupedOverdueTasks: StateFlow<Map<LocalDate, List<Task>>> = combine(
        overdueTasks,
        filterDate,
        selectedCategoryIds,
        selectedTag,
        searchQuery
    ) { tasks, date, catIds, tag, query ->
        val filteredTasks = tasks.filter { task ->
            val taskDate = task.endDateTime?.toLocalDate()
                ?: task.startDateTime?.toLocalDate()
                ?: task.createdAt.toLocalDate()
            val matchesDate = date == null || taskDate == date
            val matchesCategory = catIds.isEmpty() || task.categoryId in catIds
            val matchesTag = tag.isNullOrBlank() || task.tags.any { it.equals(tag, ignoreCase = true) }
            val matchesSearch = FilterStateHelper.matchesTaskSearch(task, query)
            matchesDate && matchesCategory && matchesTag && matchesSearch
        }
        filteredTasks.groupBy { task ->
            task.endDateTime?.toLocalDate()
                ?: task.startDateTime?.toLocalDate()
                ?: task.createdAt.toLocalDate()
        }.toSortedMap(compareByDescending { it })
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

    private val _recurringActionDialog = MutableSharedFlow<RecurringActionDialogState>()
    val recurringActionDialog: SharedFlow<RecurringActionDialogState> = _recurringActionDialog.asSharedFlow()

    private var pendingRecurringAction: PendingRecurringAction? = null

    fun setFilterDate(date: LocalDate?) {
        _filterDate.value = date
    }

    fun toggleCategoryFilter(categoryId: String) {
        val current = _selectedCategoryIds.value
        _selectedCategoryIds.value = if (categoryId in current) current - categoryId else current + categoryId
    }

    fun toggleTagFilter(tag: String) {
        _selectedTag.value = if (_selectedTag.value.equals(tag, ignoreCase = true)) null else tag
    }

    fun clearTagFilter() {
        _selectedTag.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun resetAllFilters() {
        _filterDate.value = null
        _selectedCategoryIds.value = emptySet()
        _selectedTag.value = null
    }

    fun completeTask(taskId: String) {
        viewModelScope.launch {
            taskRepository.updateTaskStatus(taskId, TaskStatus.COMPLETED)
        }
    }

    fun toggleTaskCompletion(taskId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            val status = if (isCompleted) TaskStatus.COMPLETED else TaskStatus.PENDING
            taskRepository.updateTaskStatus(taskId, status)
        }
    }

    fun moveTaskToToday(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(TaskPostponeHelper.moveToToday(task))
        }
    }

    fun moveTaskToTomorrow(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(TaskPostponeHelper.moveToTomorrow(task))
        }
    }

    fun restoreTask(previousTask: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(previousTask.copy(updatedAt = LocalDateTime.now()))
        }
    }

    fun moveAllOverdueToToday(onMoved: (List<Task>) -> Unit) {
        val snapshot = overdueTasks.value.toList()
        if (snapshot.isEmpty()) return
        viewModelScope.launch {
            snapshot.forEach { task ->
                taskRepository.updateTask(TaskPostponeHelper.moveToToday(task))
            }
            onMoved(snapshot)
        }
    }

    fun restoreTasks(previousTasks: List<Task>) {
        viewModelScope.launch {
            val now = LocalDateTime.now()
            previousTasks.forEach { task ->
                taskRepository.updateTask(task.copy(updatedAt = now))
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
