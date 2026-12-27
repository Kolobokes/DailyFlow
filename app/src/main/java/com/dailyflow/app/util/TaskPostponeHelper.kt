package com.dailyflow.app.util

import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Pure JVM helper for rescheduling tasks to tomorrow (+1 day) or today while preserving
 * time-of-day and exact duration.
 */
object TaskPostponeHelper {

    private val defaultDuration: Duration = Duration.ofHours(1)
    private val defaultStartTime: LocalTime = LocalTime.of(9, 0)

    /**
     * Computes new (startDateTime, endDateTime) when postponing a task to tomorrow:
     * - If the task is scheduled for today or earlier (overdue), moves it to [today] + 1 day
     *   keeping the same time of day and duration.
     * - If the task is already scheduled in the future (after [today]), shifts it forward by +1 day.
     * - If the task has no start time, places it tomorrow at 09:00–10:00.
     */
    fun shiftDateTimesToTomorrow(
        startDateTime: LocalDateTime?,
        endDateTime: LocalDateTime?,
        today: LocalDate = LocalDate.now()
    ): Pair<LocalDateTime, LocalDateTime> {
        val tomorrow = today.plusDays(1)
        if (startDateTime == null) {
            val newStart = LocalDateTime.of(tomorrow, defaultStartTime)
            return newStart to newStart.plus(defaultDuration)
        }
        val duration = resolveDuration(startDateTime, endDateTime)
        val targetDate = if (!startDateTime.toLocalDate().isAfter(today)) {
            tomorrow
        } else {
            startDateTime.toLocalDate().plusDays(1)
        }
        val newStart = LocalDateTime.of(targetDate, startDateTime.toLocalTime())
        return newStart to newStart.plus(duration)
    }

    /**
     * Computes new (startDateTime, endDateTime) when moving an overdue/other task to [today],
     * preserving time of day and exact duration.
     */
    fun shiftDateTimesToToday(
        startDateTime: LocalDateTime?,
        endDateTime: LocalDateTime?,
        today: LocalDate = LocalDate.now()
    ): Pair<LocalDateTime, LocalDateTime> {
        if (startDateTime == null) {
            val newStart = LocalDateTime.of(today, defaultStartTime)
            return newStart to newStart.plus(defaultDuration)
        }
        val duration = resolveDuration(startDateTime, endDateTime)
        val newStart = LocalDateTime.of(today, startDateTime.toLocalTime())
        return newStart to newStart.plus(duration)
    }

    fun moveToTomorrow(
        task: Task,
        today: LocalDate = LocalDate.now(),
        now: LocalDateTime = LocalDateTime.now()
    ): Task {
        val (newStart, newEnd) = shiftDateTimesToTomorrow(task.startDateTime, task.endDateTime, today)
        return task.copy(
            startDateTime = newStart,
            endDateTime = newEnd,
            status = if (task.status == TaskStatus.CANCELLED) TaskStatus.PENDING else task.status,
            updatedAt = now
        )
    }

    fun moveToToday(
        task: Task,
        today: LocalDate = LocalDate.now(),
        now: LocalDateTime = LocalDateTime.now()
    ): Task {
        val (newStart, newEnd) = shiftDateTimesToToday(task.startDateTime, task.endDateTime, today)
        return task.copy(
            startDateTime = newStart,
            endDateTime = newEnd,
            status = if (task.status == TaskStatus.CANCELLED) TaskStatus.PENDING else task.status,
            updatedAt = now
        )
    }

    private fun resolveDuration(start: LocalDateTime, end: LocalDateTime?): Duration {
        if (end == null || !end.isAfter(start)) return defaultDuration
        return Duration.between(start, end)
    }
}
