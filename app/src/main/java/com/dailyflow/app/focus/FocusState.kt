package com.dailyflow.app.focus

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import java.time.Duration
import java.util.Locale

enum class FocusStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class FocusSessionState(
    val taskId: String? = null,
    val taskTitle: String = "",
    val categoryName: String? = null,
    val categoryColorHex: String? = null,
    val totalSeconds: Int = DEFAULT_FOCUS_MINUTES * 60,
    val remainingSeconds: Int = DEFAULT_FOCUS_MINUTES * 60,
    val status: FocusStatus = FocusStatus.IDLE
) {
    val isActiveSession: Boolean
        get() = taskId != null && (status == FocusStatus.RUNNING || status == FocusStatus.PAUSED)

    val progressFraction: Float
        get() = if (totalSeconds <= 0) {
            0f
        } else {
            ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        }

    val formattedRemainingTime: String
        get() {
            val safe = remainingSeconds.coerceAtLeast(0)
            val hours = safe / 3600
            val minutes = (safe % 3600) / 60
            val seconds = safe % 60
            return if (hours > 0) {
                String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
            }
        }

    companion object {
        const val DEFAULT_FOCUS_MINUTES = 25
        val PRESET_MINUTES = listOf(15, 25, 45, 60)

        fun defaultDurationMinutesForTask(task: Task, category: Category? = null): Int {
            val start = task.startDateTime
            val end = task.endDateTime
            if (start != null && end != null && end.isAfter(start)) {
                val planned = Duration.between(start, end).toMinutes().toInt()
                if (planned in 5..180) {
                    return planned
                }
            }
            category?.defaultDurationMinutes?.let { catDuration ->
                if (catDuration in 5..180) {
                    return catDuration
                }
            }
            return DEFAULT_FOCUS_MINUTES
        }
    }
}
