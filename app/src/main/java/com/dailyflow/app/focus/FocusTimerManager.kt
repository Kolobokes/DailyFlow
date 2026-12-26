package com.dailyflow.app.focus

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusTimerManager internal constructor(
    private val controller: FocusServiceController,
    private val clockMillis: () -> Long,
    private val scope: CoroutineScope,
    private val autoTick: Boolean
) {
    @Inject
    constructor(
        serviceController: AndroidFocusServiceController
    ) : this(
        controller = serviceController,
        clockMillis = { System.currentTimeMillis() },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        autoTick = true
    )

    private val _state = MutableStateFlow(FocusSessionState())
    val state: StateFlow<FocusSessionState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var targetEndTimeMillis: Long = 0L

    fun prepareTask(task: Task, category: Category?) {
        val current = _state.value
        if (current.taskId == task.id && current.status != FocusStatus.IDLE) {
            _state.value = current.copy(
                taskTitle = task.title,
                categoryName = category?.name,
                categoryColorHex = category?.color
            )
            return
        }

        stopTicker()
        if (current.isActiveSession) {
            controller.stopService()
        }

        val minutes = FocusSessionState.defaultDurationMinutesForTask(task, category)
        val totalSec = minutes * 60
        _state.value = FocusSessionState(
            taskId = task.id,
            taskTitle = task.title,
            categoryName = category?.name,
            categoryColorHex = category?.color,
            totalSeconds = totalSec,
            remainingSeconds = totalSec,
            status = FocusStatus.IDLE
        )
    }

    fun startOrResume() {
        val current = _state.value
        if (current.status == FocusStatus.RUNNING) return

        val remaining = if (current.status == FocusStatus.COMPLETED || current.remainingSeconds <= 0) {
            current.totalSeconds
        } else {
            current.remainingSeconds
        }

        targetEndTimeMillis = clockMillis() + remaining * 1000L
        val updated = current.copy(
            remainingSeconds = remaining,
            status = FocusStatus.RUNNING
        )
        _state.value = updated
        controller.syncOngoingService(updated)
        startTicker()
    }

    fun pause() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return

        syncRemainingFromClock()
        stopTicker()
        val paused = _state.value.copy(status = FocusStatus.PAUSED)
        _state.value = paused
        controller.syncOngoingService(paused)
    }

    fun togglePlayPause() {
        if (_state.value.status == FocusStatus.RUNNING) {
            pause()
        } else {
            startOrResume()
        }
    }

    fun addMinutes(minutes: Int = 5) {
        if (minutes <= 0) return
        val deltaSec = minutes * 60
        val current = _state.value
        val newTotal = current.totalSeconds + deltaSec
        val newRemaining = current.remainingSeconds + deltaSec

        if (current.status == FocusStatus.RUNNING) {
            targetEndTimeMillis += deltaSec * 1000L
            val updated = current.copy(
                totalSeconds = newTotal,
                remainingSeconds = newRemaining
            )
            _state.value = updated
            controller.syncOngoingService(updated)
        } else {
            val nextStatus = if (current.status == FocusStatus.COMPLETED) FocusStatus.PAUSED else current.status
            val updated = current.copy(
                totalSeconds = newTotal,
                remainingSeconds = newRemaining,
                status = nextStatus
            )
            _state.value = updated
            if (updated.isActiveSession) {
                controller.syncOngoingService(updated)
            }
        }
    }

    fun selectPresetMinutes(minutes: Int) {
        if (minutes <= 0) return
        stopTicker()
        val current = _state.value
        val sec = minutes * 60
        val wasActive = current.isActiveSession
        val updated = current.copy(
            totalSeconds = sec,
            remainingSeconds = sec,
            status = FocusStatus.IDLE
        )
        _state.value = updated
        if (wasActive) {
            controller.stopService()
        }
    }

    fun reset() {
        stopTicker()
        val current = _state.value
        val updated = current.copy(
            remainingSeconds = current.totalSeconds,
            status = FocusStatus.IDLE
        )
        _state.value = updated
        controller.stopService()
    }

    fun stop() {
        stopTicker()
        _state.value = FocusSessionState()
        controller.stopService()
    }

    internal fun tickOnce() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return

        val remainingMillis = targetEndTimeMillis - clockMillis()
        if (remainingMillis <= 0L) {
            stopTicker()
            val completed = current.copy(
                remainingSeconds = 0,
                status = FocusStatus.COMPLETED
            )
            _state.value = completed
            controller.notifyCompleted(completed)
        } else {
            val remainingSec = ((remainingMillis + 999L) / 1000L).toInt()
            if (remainingSec != current.remainingSeconds) {
                val updated = current.copy(remainingSeconds = remainingSec)
                _state.value = updated
                controller.syncOngoingService(updated)
            }
        }
    }

    private fun syncRemainingFromClock() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return
        val remainingMillis = (targetEndTimeMillis - clockMillis()).coerceAtLeast(0L)
        val remainingSec = ((remainingMillis + 999L) / 1000L).toInt()
        _state.value = current.copy(remainingSeconds = remainingSec)
    }

    private fun startTicker() {
        if (!autoTick) return
        stopTicker()
        tickerJob = scope.launch {
            while (_state.value.status == FocusStatus.RUNNING) {
                delay(500L)
                tickOnce()
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}
