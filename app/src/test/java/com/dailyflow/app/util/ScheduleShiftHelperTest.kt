package com.dailyflow.app.util

import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleShiftHelperTest {

    private fun task(
        id: String,
        startHour: Int,
        startMin: Int,
        endHour: Int,
        endMin: Int,
        status: TaskStatus = TaskStatus.PENDING
    ): Task = Task(
        id = id,
        title = "Task $id",
        startDateTime = LocalDateTime.of(2026, 12, 24, startHour, startMin),
        endDateTime = LocalDateTime.of(2026, 12, 24, endHour, endMin),
        status = status
    )

    @Test
    fun findHeroTask_returnsActiveTaskWithProgress() {
        val now = LocalDateTime.of(2026, 12, 24, 10, 30)
        val tasks = listOf(
            task("1", 8, 0, 9, 0, TaskStatus.COMPLETED),
            task("2", 10, 0, 11, 0, TaskStatus.PENDING),
            task("3", 12, 0, 13, 0, TaskStatus.PENDING)
        )

        val hero = ScheduleShiftHelper.findHeroTask(tasks, now)

        assertNotNull(hero)
        assertEquals("2", hero!!.task.id)
        assertTrue(hero.isActiveNow)
        assertEquals(0.5f, hero.progressFraction, 0.01f)
        assertEquals(30L, hero.remainingMinutes)
    }

    @Test
    fun findHeroTask_returnsNextUpcomingWhenNoneActive() {
        val now = LocalDateTime.of(2026, 12, 24, 9, 15)
        val tasks = listOf(
            task("1", 8, 0, 9, 0, TaskStatus.COMPLETED),
            task("2", 10, 0, 11, 0, TaskStatus.PENDING)
        )

        val hero = ScheduleShiftHelper.findHeroTask(tasks, now)

        assertNotNull(hero)
        assertEquals("2", hero!!.task.id)
        assertFalse(hero.isActiveNow)
        assertEquals(45L, hero.startsInMinutes)
    }

    @Test
    fun findHeroTask_returnsNullWhenAllCompleted() {
        val now = LocalDateTime.of(2026, 12, 24, 9, 15)
        val tasks = listOf(
            task("1", 10, 0, 11, 0, TaskStatus.COMPLETED)
        )

        assertNull(ScheduleShiftHelper.findHeroTask(tasks, now))
    }

    @Test
    fun computeScheduleShift_cascadesOverlappingTasksOnly() {
        val tasks = listOf(
            task("a", 10, 0, 11, 0),
            task("b", 11, 0, 12, 0),
            task("c", 14, 0, 15, 0)
        )

        val shifted = ScheduleShiftHelper.computeScheduleShift(tasks, anchorTaskId = "a", shiftMinutes = 15L)

        assertEquals(2, shifted.size)
        assertEquals(LocalDateTime.of(2026, 12, 24, 10, 15), shifted[0].startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 24, 11, 15), shifted[0].endDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 24, 11, 15), shifted[1].startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 24, 12, 15), shifted[1].endDateTime)
    }
}
