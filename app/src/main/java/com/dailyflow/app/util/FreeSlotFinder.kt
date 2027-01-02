package com.dailyflow.app.util

import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Pure JVM helper that finds the earliest upcoming free time slot on a given date,
 * respecting current time, scheduled non-cancelled tasks, and timed calendar events.
 */
object FreeSlotFinder {

    private const val STEP_MINUTES = 15
    private const val MIN_BUFFER_MINUTES = 5
    private const val MINUTES_PER_DAY = 24 * 60

    data class BusyInterval(val startMinute: Int, val endMinute: Int)

    /**
     * Finds the first free [durationMinutes] slot on [date]:
     * - On [now]'s date: starts at the next 15-min boundary at least 5 minutes after [now].
     * - On future/other dates: starts at [defaultStartHour]:00.
     * - Skips any interval overlapping non-cancelled tasks or timed external events.
     */
    fun findNextFreeSlot(
        date: LocalDate,
        existingTasks: List<Task>,
        externalEvents: List<ExternalCalendarEvent> = emptyList(),
        durationMinutes: Int = 60,
        now: LocalDateTime = LocalDateTime.now(),
        defaultStartHour: Int = 9
    ): LocalTime {
        val safeDuration = durationMinutes.coerceIn(15, 240)
        val dayStart = date.atStartOfDay()
        val dayEnd = dayStart.plusDays(1)

        val busy = buildList {
            existingTasks.forEach { task ->
                if (task.status == TaskStatus.CANCELLED) return@forEach
                val start = task.startDateTime ?: return@forEach
                val end = task.endDateTime ?: start.plusHours(1)
                if (!end.isAfter(dayStart) || !start.isBefore(dayEnd)) return@forEach
                val clampedStart = if (start.isBefore(dayStart)) 0 else start.hour * 60 + start.minute
                val clampedEnd = if (!end.isBefore(dayEnd)) MINUTES_PER_DAY else end.hour * 60 + end.minute
                if (clampedEnd > clampedStart) {
                    add(BusyInterval(clampedStart, clampedEnd))
                }
            }
            externalEvents.forEach { event ->
                if (event.isAllDay) return@forEach
                val start = event.startDateTime
                val end = event.endDateTime
                if (!end.isAfter(dayStart) || !start.isBefore(dayEnd)) return@forEach
                val clampedStart = if (start.isBefore(dayStart)) 0 else start.hour * 60 + start.minute
                val clampedEnd = if (!end.isBefore(dayEnd)) MINUTES_PER_DAY else end.hour * 60 + end.minute
                if (clampedEnd > clampedStart) {
                    add(BusyInterval(clampedStart, clampedEnd))
                }
            }
        }

        val initialStartMinute = if (date == now.toLocalDate()) {
            val nowMinutes = now.hour * 60 + now.minute + MIN_BUFFER_MINUTES
            val rounded = ((nowMinutes + STEP_MINUTES - 1) / STEP_MINUTES) * STEP_MINUTES
            rounded.coerceAtMost(MINUTES_PER_DAY - STEP_MINUTES)
        } else {
            defaultStartHour * 60
        }

        val maxStartMinute = (MINUTES_PER_DAY - safeDuration).coerceAtLeast(0)
        var candidate = initialStartMinute
        while (candidate <= maxStartMinute) {
            val candidateEnd = candidate + safeDuration
            val conflict = busy.firstOrNull { candidate < it.endMinute && candidateEnd > it.startMinute }
            if (conflict == null) {
                return LocalTime.of(candidate / 60, candidate % 60)
            }
            // Jump past the conflicting block, rounded up to STEP_MINUTES
            val afterConflict = ((conflict.endMinute + STEP_MINUTES - 1) / STEP_MINUTES) * STEP_MINUTES
            candidate = maxOf(candidate + STEP_MINUTES, afterConflict)
        }

        // Fallback if the rest of the day is completely full
        val fallbackMinute = initialStartMinute.coerceIn(0, MINUTES_PER_DAY - STEP_MINUTES)
        return LocalTime.of(fallbackMinute / 60, fallbackMinute % 60)
    }
}
