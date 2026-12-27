package com.dailyflow.app.util

import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import java.time.LocalDate

enum class TaskDatePreset {
    ALL,
    TODAY,
    TOMORROW,
    THIS_WEEK,
    CUSTOM
}

enum class TaskSortOrder {
    BY_DATE,
    BY_PRIORITY
}

enum class NoteTypeFilter {
    ALL,
    CHECKLISTS,
    TEXT_ONLY
}

/**
 * Pure JVM helper for unified task/note/overdue filtering, search, sorting,
 * and active filter badge counting across screens.
 */
object FilterStateHelper {

    fun matchesTaskSearch(task: Task, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        if (task.title.contains(q, ignoreCase = true)) return true
        if (task.description?.contains(q, ignoreCase = true) == true) return true
        if (task.tags.any { it.contains(q, ignoreCase = true) || "#$it".contains(q, ignoreCase = true) }) {
            return true
        }
        if (task.subtasks?.any { it.text.contains(q, ignoreCase = true) } == true) {
            return true
        }
        return false
    }

    fun matchesDatePreset(
        date: LocalDate?,
        preset: TaskDatePreset,
        customDate: LocalDate?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        return when (preset) {
            TaskDatePreset.ALL -> true
            TaskDatePreset.TODAY -> date == today
            TaskDatePreset.TOMORROW -> date == today.plusDays(1)
            TaskDatePreset.THIS_WEEK -> date != null && !date.isBefore(today) && !date.isAfter(today.plusDays(6))
            TaskDatePreset.CUSTOM -> customDate == null || date == customDate
        }
    }

    fun matchesNoteType(note: Note, filter: NoteTypeFilter): Boolean = when (filter) {
        NoteTypeFilter.ALL -> true
        NoteTypeFilter.CHECKLISTS -> note.isChecklist
        NoteTypeFilter.TEXT_ONLY -> !note.isChecklist
    }

    fun sortTasksInDayGroup(tasks: List<Task>, sortOrder: TaskSortOrder): List<Task> {
        return when (sortOrder) {
            TaskSortOrder.BY_DATE -> tasks.sortedBy { it.startDateTime }
            TaskSortOrder.BY_PRIORITY -> tasks.sortedWith(
                compareBy<Task> { priorityWeight(it.priority) }
                    .thenBy { it.startDateTime }
            )
        }
    }

    private fun priorityWeight(priority: Priority): Int = when (priority) {
        Priority.HIGH -> 0
        Priority.MEDIUM -> 1
        Priority.LOW -> 2
    }

    fun countActiveTaskFilters(
        isStatusNonDefault: Boolean,
        datePreset: TaskDatePreset,
        selectedCategoryCount: Int,
        selectedTag: String?,
        sortOrder: TaskSortOrder
    ): Int {
        var count = 0
        if (isStatusNonDefault) count++
        if (datePreset != TaskDatePreset.ALL) count++
        count += selectedCategoryCount
        if (!selectedTag.isNullOrBlank()) count++
        if (sortOrder != TaskSortOrder.BY_DATE) count++
        return count
    }

    fun countActiveNoteFilters(
        selectedCategoryId: String?,
        selectedTag: String?,
        noteType: NoteTypeFilter,
        showCompleted: Boolean,
        pinnedOnly: Boolean
    ): Int {
        var count = 0
        if (!selectedCategoryId.isNullOrBlank()) count++
        if (!selectedTag.isNullOrBlank()) count++
        if (noteType != NoteTypeFilter.ALL) count++
        if (showCompleted) count++
        if (pinnedOnly) count++
        return count
    }

    fun countActiveDayLensFilters(
        categoryId: String?,
        tag: String?,
        hideCompleted: Boolean
    ): Int {
        var count = 0
        if (!categoryId.isNullOrBlank()) count++
        if (!tag.isNullOrBlank()) count++
        if (hideCompleted) count++
        return count
    }

    fun countActiveOverdueFilters(
        date: LocalDate?,
        selectedCategoryCount: Int,
        selectedTag: String?
    ): Int {
        var count = 0
        if (date != null) count++
        count += selectedCategoryCount
        if (!selectedTag.isNullOrBlank()) count++
        return count
    }

    fun countActiveAnalyticsFilters(
        isPeriodNonDefault: Boolean,
        selectedCategoryCount: Int
    ): Int {
        var count = 0
        if (isPeriodNonDefault) count++
        count += selectedCategoryCount
        return count
    }
}
