package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

data class MonthDaySummary(
    val date: LocalDate,
    val taskCategoryColors: List<String?>,
    val activeTaskCount: Int,
    val completedTaskCount: Int,
    val hasOverdue: Boolean,
    val noteCount: Int
) {
    val totalTaskCount: Int get() = activeTaskCount + completedTaskCount
    val hasAnyItems: Boolean get() = totalTaskCount > 0 || noteCount > 0
}

/**
 * Pure JVM helper for building Monday-first month calendar grids and per-day task/note markers.
 */
object MonthCalendarHelper {

    /**
     * Returns a flat list of cells (multiple of 7) for a Monday-first month grid.
     * Leading/trailing slots outside [yearMonth] are represented as `null`.
     */
    fun buildMonthGridDates(yearMonth: YearMonth): List<LocalDate?> {
        val firstDay = yearMonth.atDay(1)
        val leadingEmpty = (firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
        val daysInMonth = yearMonth.lengthOfMonth()
        val cells = ArrayList<LocalDate?>(42)
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(yearMonth.atDay(day))
        }
        val remainder = cells.size % 7
        if (remainder != 0) {
            repeat(7 - remainder) { cells.add(null) }
        }
        return cells
    }

    /**
     * Summarizes tasks and dated notes into per-day marker metadata for [yearMonth].
     * Cancelled tasks are excluded from markers so deferred/active plans stand out clearly.
     */
    fun summarizeMonth(
        tasks: List<Task>,
        notes: List<Note>,
        categoriesById: Map<String, Category>,
        yearMonth: YearMonth,
        now: LocalDateTime = LocalDateTime.now()
    ): Map<LocalDate, MonthDaySummary> {
        val monthStart = yearMonth.atDay(1)
        val monthEnd = yearMonth.atEndOfMonth()

        val tasksByDate = tasks
            .filter { it.status != TaskStatus.CANCELLED }
            .mapNotNull { task ->
                val date = task.startDateTime?.toLocalDate() ?: return@mapNotNull null
                if (date.isBefore(monthStart) || date.isAfter(monthEnd)) return@mapNotNull null
                date to task
            }
            .groupBy({ it.first }, { it.second })

        val notesByDate = notes
            .mapNotNull { note ->
                val date = note.dateTime?.toLocalDate() ?: return@mapNotNull null
                if (date.isBefore(monthStart) || date.isAfter(monthEnd)) return@mapNotNull null
                date to note
            }
            .groupBy({ it.first }, { it.second })

        val allDates = (tasksByDate.keys + notesByDate.keys)
        return allDates.associateWith { date ->
            val dayTasks = tasksByDate[date].orEmpty()
            val pending = dayTasks.filter { it.status == TaskStatus.PENDING }
            val completed = dayTasks.filter { it.status == TaskStatus.COMPLETED }
            val hasOverdue = pending.any { it.endDateTime?.isBefore(now) == true }

            // Prioritize pending task category colors, then completed, keeping up to 3 distinct dots
            val orderedForColors = pending + completed
            val colors = LinkedHashSet<String?>()
            for (t in orderedForColors) {
                if (colors.size >= 3) break
                colors.add(t.categoryId?.let { categoriesById[it]?.color })
            }

            MonthDaySummary(
                date = date,
                taskCategoryColors = colors.toList(),
                activeTaskCount = pending.size,
                completedTaskCount = completed.size,
                hasOverdue = hasOverdue,
                noteCount = notesByDate[date]?.size ?: 0
            )
        }
    }
}
