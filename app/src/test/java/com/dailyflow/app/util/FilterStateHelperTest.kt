package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class FilterStateHelperTest {

    private val today = LocalDate.of(2026, 12, 27)

    @Test
    fun matchesTaskSearch_checksTitleDescriptionSubtasksAndTags() {
        val task = Task(
            id = "t1",
            title = "Prepare release",
            description = "Upload APK to internal track",
            tags = listOf("android", "urgent"),
            subtasks = listOf(ChecklistItem("s1", "Run unit tests", false))
        )

        assertTrue(FilterStateHelper.matchesTaskSearch(task, ""))
        assertTrue(FilterStateHelper.matchesTaskSearch(task, "release"))
        assertTrue(FilterStateHelper.matchesTaskSearch(task, "APK"))
        assertTrue(FilterStateHelper.matchesTaskSearch(task, "#urgent"))
        assertTrue(FilterStateHelper.matchesTaskSearch(task, "unit tests"))
        assertFalse(FilterStateHelper.matchesTaskSearch(task, "groceries"))
    }

    @Test
    fun matchesDatePreset_evaluatesAllPresetsAccurately() {
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)
        val day6 = today.plusDays(6)
        val day7 = today.plusDays(7)

        assertTrue(FilterStateHelper.matchesDatePreset(yesterday, TaskDatePreset.ALL, null, today))
        assertTrue(FilterStateHelper.matchesDatePreset(today, TaskDatePreset.TODAY, null, today))
        assertFalse(FilterStateHelper.matchesDatePreset(tomorrow, TaskDatePreset.TODAY, null, today))
        assertTrue(FilterStateHelper.matchesDatePreset(tomorrow, TaskDatePreset.TOMORROW, null, today))
        assertTrue(FilterStateHelper.matchesDatePreset(day6, TaskDatePreset.THIS_WEEK, null, today))
        assertFalse(FilterStateHelper.matchesDatePreset(day7, TaskDatePreset.THIS_WEEK, null, today))
        assertFalse(FilterStateHelper.matchesDatePreset(yesterday, TaskDatePreset.THIS_WEEK, null, today))
        assertTrue(FilterStateHelper.matchesDatePreset(day7, TaskDatePreset.CUSTOM, day7, today))
        assertFalse(FilterStateHelper.matchesDatePreset(today, TaskDatePreset.CUSTOM, day7, today))
    }

    @Test
    fun sortTasksInDayGroup_sortsByPriorityThenTime() {
        val lowEarly = Task(
            id = "low",
            title = "Low",
            priority = Priority.LOW,
            startDateTime = LocalDateTime.of(2026, 12, 27, 8, 0)
        )
        val highLate = Task(
            id = "high_late",
            title = "High late",
            priority = Priority.HIGH,
            startDateTime = LocalDateTime.of(2026, 12, 27, 15, 0)
        )
        val highEarly = Task(
            id = "high_early",
            title = "High early",
            priority = Priority.HIGH,
            startDateTime = LocalDateTime.of(2026, 12, 27, 10, 0)
        )
        val medium = Task(
            id = "med",
            title = "Medium",
            priority = Priority.MEDIUM,
            startDateTime = LocalDateTime.of(2026, 12, 27, 9, 0)
        )

        val byDate = FilterStateHelper.sortTasksInDayGroup(listOf(highLate, lowEarly, highEarly, medium), TaskSortOrder.BY_DATE)
        assertEquals(listOf("low", "med", "high_early", "high_late"), byDate.map { it.id })

        val byPriority = FilterStateHelper.sortTasksInDayGroup(listOf(highLate, lowEarly, highEarly, medium), TaskSortOrder.BY_PRIORITY)
        assertEquals(listOf("high_early", "high_late", "med", "low"), byPriority.map { it.id })
    }

    @Test
    fun matchesNoteType_andFilterCountersWorkProperly() {
        val textNote = Note(id = "n1", title = "Idea", content = "Details", isChecklist = false)
        val checkNote = Note(id = "n2", title = "Shop", content = "", isChecklist = true)

        assertTrue(FilterStateHelper.matchesNoteType(textNote, NoteTypeFilter.ALL))
        assertTrue(FilterStateHelper.matchesNoteType(textNote, NoteTypeFilter.TEXT_ONLY))
        assertFalse(FilterStateHelper.matchesNoteType(textNote, NoteTypeFilter.CHECKLISTS))
        assertTrue(FilterStateHelper.matchesNoteType(checkNote, NoteTypeFilter.CHECKLISTS))
        assertFalse(FilterStateHelper.matchesNoteType(checkNote, NoteTypeFilter.TEXT_ONLY))

        assertEquals(
            5,
            FilterStateHelper.countActiveTaskFilters(
                isStatusNonDefault = true,
                datePreset = TaskDatePreset.TODAY,
                selectedCategoryCount = 2,
                selectedTag = null,
                sortOrder = TaskSortOrder.BY_PRIORITY
            )
        )
        assertEquals(
            3,
            FilterStateHelper.countActiveNoteFilters(
                selectedCategoryId = "work",
                selectedTag = "ideas",
                noteType = NoteTypeFilter.CHECKLISTS,
                showCompleted = false,
                pinnedOnly = false
            )
        )
        assertEquals(2, FilterStateHelper.countActiveDayLensFilters("work", null, true))
        assertEquals(3, FilterStateHelper.countActiveOverdueFilters(today, 1, "urgent"))
        assertEquals(3, FilterStateHelper.countActiveAnalyticsFilters(isPeriodNonDefault = true, selectedCategoryCount = 2))
        assertEquals(0, FilterStateHelper.countActiveAnalyticsFilters(isPeriodNonDefault = false, selectedCategoryCount = 0))
    }
}
