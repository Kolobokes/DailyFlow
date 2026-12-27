package com.dailyflow.app.util

import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TaskPostponeHelperTest {

    private val today = LocalDate.of(2026, 12, 27)
    private val now = LocalDateTime.of(2026, 12, 27, 12, 0)

    @Test
    fun moveToTomorrow_shiftsTodayTaskToTomorrowPreservingDuration() {
        val task = Task(
            id = "t1",
            title = "Standup",
            startDateTime = LocalDateTime.of(2026, 12, 27, 10, 30),
            endDateTime = LocalDateTime.of(2026, 12, 27, 11, 15)
        )
        val moved = TaskPostponeHelper.moveToTomorrow(task, today = today, now = now)
        assertEquals(LocalDateTime.of(2026, 12, 28, 10, 30), moved.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 28, 11, 15), moved.endDateTime)
    }

    @Test
    fun moveToTomorrow_movesOverdueTaskToActualTomorrow() {
        val task = Task(
            id = "t2",
            title = "Pay bills",
            startDateTime = LocalDateTime.of(2026, 12, 20, 14, 0),
            endDateTime = LocalDateTime.of(2026, 12, 20, 15, 30)
        )
        val moved = TaskPostponeHelper.moveToTomorrow(task, today = today, now = now)
        assertEquals(LocalDateTime.of(2026, 12, 28, 14, 0), moved.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 28, 15, 30), moved.endDateTime)
    }

    @Test
    fun moveToTomorrow_shiftsFutureTaskForwardByOneDay() {
        val task = Task(
            id = "t3",
            title = "Future meeting",
            startDateTime = LocalDateTime.of(2026, 12, 29, 9, 0),
            endDateTime = LocalDateTime.of(2026, 12, 29, 10, 0)
        )
        val moved = TaskPostponeHelper.moveToTomorrow(task, today = today, now = now)
        assertEquals(LocalDateTime.of(2026, 12, 30, 9, 0), moved.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 30, 10, 0), moved.endDateTime)
    }

    @Test
    fun moveToTomorrow_handlesUnscheduledTaskAndCancelledStatus() {
        val task = Task(
            id = "t4",
            title = "No time",
            startDateTime = null,
            endDateTime = null,
            status = TaskStatus.CANCELLED
        )
        val moved = TaskPostponeHelper.moveToTomorrow(task, today = today, now = now)
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 0), moved.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 28, 10, 0), moved.endDateTime)
        assertEquals(TaskStatus.PENDING, moved.status)
    }

    @Test
    fun moveToToday_movesOverdueTaskToTodayPreservingTimeAndDuration() {
        val task = Task(
            id = "t5",
            title = "Review PR",
            startDateTime = LocalDateTime.of(2026, 12, 24, 16, 0),
            endDateTime = LocalDateTime.of(2026, 12, 24, 17, 45)
        )
        val moved = TaskPostponeHelper.moveToToday(task, today = today, now = now)
        assertEquals(LocalDateTime.of(2026, 12, 27, 16, 0), moved.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 27, 17, 45), moved.endDateTime)
    }
}
