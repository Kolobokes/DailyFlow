package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.focus.FocusSessionState
import com.dailyflow.app.focus.FocusTimerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusTimerManager: FocusTimerManager,
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val focusState: StateFlow<FocusSessionState> = focusTimerManager.state

    private val _taskCompletedEvent = MutableSharedFlow<Unit>()
    val taskCompletedEvent: SharedFlow<Unit> = _taskCompletedEvent.asSharedFlow()

    init {
        val requestedTaskId: String? = savedStateHandle["taskId"]
        if (!requestedTaskId.isNullOrBlank()) {
            loadTask(requestedTaskId)
        }
    }

    private fun loadTask(taskId: String) {
        viewModelScope.launch {
            val task = taskRepository.getTaskById(taskId) ?: return@launch
            val category = task.categoryId?.let { catId ->
                categoryRepository.getAllCategories().first().firstOrNull { it.id == catId }
            }
            focusTimerManager.prepareTask(task, category)
        }
    }

    fun togglePlayPause() = focusTimerManager.togglePlayPause()

    fun addFiveMinutes() = focusTimerManager.addMinutes(5)

    fun selectPreset(minutes: Int) = focusTimerManager.selectPresetMinutes(minutes)

    fun reset() = focusTimerManager.reset()

    fun stop() = focusTimerManager.stop()

    fun completeTask() {
        val taskId = focusState.value.taskId
        viewModelScope.launch {
            if (!taskId.isNullOrBlank()) {
                taskRepository.updateTaskStatus(taskId, TaskStatus.COMPLETED)
            }
            focusTimerManager.stop()
            _taskCompletedEvent.emit(Unit)
        }
    }
}
