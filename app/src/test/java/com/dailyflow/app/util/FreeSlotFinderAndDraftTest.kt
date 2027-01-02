package com.dailyflow.app.util

import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class FreeSlotFinderAndDraftTest {

    private val today = LocalDate.of(2027, 1, 2)

    @Test
    fun findNextFreeSlot_roundsUpTodayAndSkipsOccupiedTasksAndEvents() {
        val now = LocalDateTime.of(2027, 1, 2, 16, 9)
        val tasks = listOf(
            Task(
                id = "t1",
                title = "Busy 16:00-17:00",
                status = TaskStatus.PENDING,
                startDateTime = LocalDateTime.of(2027, 1, 2, 16, 0),
                endDateTime = LocalDateTime.of(2027, 1, 2, 17, 0)
            ),
            Task(
                id = "t_cancelled",
                title = "Cancelled 17:00-18:00",
                status = TaskStatus.CANCELLED,
                startDateTime = LocalDateTime.of(2027, 1, 2, 17, 0),
                endDateTime = LocalDateTime.of(2027, 1, 2, 18, 0)
            )
        )
        val events = listOf(
            ExternalCalendarEvent(
                eventId = 1L,
                calendarId = 1L,
                calendarName = "Work",
                title = "Team Sync",
                description = null,
                startDateTime = LocalDateTime.of(2027, 1, 2, 17, 0),
                endDateTime = LocalDateTime.of(2027, 1, 2, 17, 30),
                isAllDay = false,
                color = 0xFF0000
            )
        )

        val slot = FreeSlotFinder.findNextFreeSlot(
            date = today,
            existingTasks = tasks,
            externalEvents = events,
            durationMinutes = 60,
            now = now
        )
        assertEquals(LocalTime.of(17, 30), slot)
    }

    @Test
    fun findNextFreeSlot_usesUpcoming15MinSlotWhenTodayIsFree() {
        val now = LocalDateTime.of(2027, 1, 2, 16, 9)
        val slot = FreeSlotFinder.findNextFreeSlot(
            date = today,
            existingTasks = emptyList(),
            durationMinutes = 60,
            now = now
        )
        assertEquals(LocalTime.of(16, 15), slot)
    }

    @Test
    fun findNextFreeSlot_forFutureDateStartsAt0900AndSkipsBusyMorning() {
        val tomorrow = today.plusDays(1)
        val now = LocalDateTime.of(2027, 1, 2, 16, 9)
        val tasks = listOf(
            Task(
                id = "t1",
                title = "Morning standup",
                status = TaskStatus.PENDING,
                startDateTime = LocalDateTime.of(tomorrow, LocalTime.of(9, 0)),
                endDateTime = LocalDateTime.of(tomorrow, LocalTime.of(10, 15))
            )
        )
        val slot = FreeSlotFinder.findNextFreeSlot(
            date = tomorrow,
            existingTasks = tasks,
            durationMinutes = 60,
            now = now
        )
        assertEquals(LocalTime.of(10, 15), slot)
    }

    @Test
    fun quickAddDraftHolder_storesAndConsumesOneShotDrafts() {
        val holder = QuickAddDraftHolder()
        val taskDraft = QuickAddTaskDraft(
            title = "Call doctor",
            description = "Bring lab results",
            date = today,
            startTime = LocalTime.of(17, 30),
            endTime = LocalTime.of(18, 30),
            categoryId = "health",
            priority = Priority.HIGH,
            reminderEnabled = true,
            reminderMinutes = 15,
            externalCalendarId = 42L,
            tags = listOf("health", "urgent")
        )
        holder.setTaskDraft(taskDraft)
        assertEquals(taskDraft, holder.consumeTaskDraft())
        assertNull(holder.consumeTaskDraft())

        val noteDraft = QuickAddNoteDraft(
            title = "Shopping",
            content = "Milk\nBread",
            categoryId = "home",
            dateTime = today.atStartOfDay(),
            isChecklist = true,
            tags = listOf("buy")
        )
        holder.setNoteDraft(noteDraft)
        assertEquals(noteDraft, holder.consumeNoteDraft())
        assertNull(holder.consumeNoteDraft())
    }
}
