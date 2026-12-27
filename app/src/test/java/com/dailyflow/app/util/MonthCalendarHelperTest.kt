package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class MonthCalendarHelperTest {

    @Test
    fun buildMonthGridDates_alignsMondayFirstAndPadsToFullWeeks() {
        // December 2026 starts on Tuesday (1 leading empty slot before Dec 1)
        val dec2026 = YearMonth.of(2026, 12)
        val cells = MonthCalendarHelper.buildMonthGridDates(dec2026)

        assertEquals(0, cells.size % 7)
        assertNull(cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(31, cells.count { it != null })
        assertEquals(LocalDate.of(2026, 12, 31), cells.filterNotNull().last())
    }

    @Test
    fun summarizeMonth_aggregatesCategoryColorsOverdueAndNotes() {
        val dec2026 = YearMonth.of(2026, 12)
        val now = LocalDateTime.of(2026, 12, 28, 12, 0)
        val work = Category(id = "work", name = "Work", color = "#3B82F6", icon = "work")
        val home = Category(id = "home", name = "Home", color = "#10B981", icon = "home")

        val tasks = listOf(
            Task(
                id = "t1",
                title = "Overdue task",
                categoryId = "work",
                status = TaskStatus.PENDING,
                startDateTime = LocalDateTime.of(2026, 12, 27, 9, 0),
                endDateTime = LocalDateTime.of(2026, 12, 27, 10, 0)
            ),
            Task(
                id = "t2",
                title = "Done task",
                categoryId = "home",
                status = TaskStatus.COMPLETED,
                startDateTime = LocalDateTime.of(2026, 12, 27, 14, 0),
                endDateTime = LocalDateTime.of(2026, 12, 27, 15, 0)
            ),
            Task(
                id = "t3",
                title = "Cancelled task",
                categoryId = "work",
                status = TaskStatus.CANCELLED,
                startDateTime = LocalDateTime.of(2026, 12, 29, 10, 0),
                endDateTime = LocalDateTime.of(2026, 12, 29, 11, 0)
            ),
            Task(
                id = "t4",
                title = "Next month task",
                categoryId = "work",
                status = TaskStatus.PENDING,
                startDateTime = LocalDateTime.of(2027, 1, 2, 10, 0),
                endDateTime = LocalDateTime.of(2027, 1, 2, 11, 0)
            )
        )

        val notes = listOf(
            Note(
                id = "n1",
                title = "Ideas",
                content = "...",
                dateTime = LocalDateTime.of(2026, 12, 27, 0, 0)
            ),
            Note(
                id = "n2",
                title = "Note on 30th",
                content = "...",
                dateTime = LocalDateTime.of(2026, 12, 30, 0, 0)
            ),
            Note(
                id = "n3",
                title = "Undated note",
                content = "...",
                dateTime = null
            )
        )

        val summary = MonthCalendarHelper.summarizeMonth(
            tasks = tasks,
            notes = notes,
            categoriesById = mapOf("work" to work, "home" to home),
            yearMonth = dec2026,
            now = now
        )

        val day27 = summary[LocalDate.of(2026, 12, 27)]!!
        assertEquals(1, day27.activeTaskCount)
        assertEquals(1, day27.completedTaskCount)
        assertEquals(1, day27.noteCount)
        assertTrue(day27.hasOverdue)
        assertEquals(listOf("#3B82F6", "#10B981"), day27.taskCategoryColors)

        // Cancelled task on Dec 29 is excluded
        assertFalse(summary.containsKey(LocalDate.of(2026, 12, 29)))

        // Note-only day on Dec 30
        val day30 = summary[LocalDate.of(2026, 12, 30)]!!
        assertEquals(0, day30.totalTaskCount)
        assertEquals(1, day30.noteCount)
        assertFalse(day30.hasOverdue)

        // Jan 2027 excluded
        assertFalse(summary.containsKey(LocalDate.of(2027, 1, 2)))
    }
}
