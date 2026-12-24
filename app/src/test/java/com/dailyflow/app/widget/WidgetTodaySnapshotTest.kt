package com.dailyflow.app.widget

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WidgetTodaySnapshotTest {

    private fun task(
        id: String,
        title: String,
        hour: Int,
        endHour: Int,
        status: TaskStatus = TaskStatus.PENDING,
        categoryId: String? = null
    ): Task = Task(
        id = id,
        title = title,
        startDateTime = LocalDateTime.of(2026, 12, 24, hour, 0),
        endDateTime = LocalDateTime.of(2026, 12, 24, endHour, 0),
        status = status,
        categoryId = categoryId
    )

    @Test
    fun build_extractsActiveHeroAndSortsRemainingPendingBeforeCompleted() {
        val now = LocalDateTime.of(2026, 12, 24, 10, 30)
        val categories = listOf(
            Category(id = "work", name = "Work", color = "#4F6AF5", icon = "work")
        )
        val tasks = listOf(
            task("done", "Morning run", 8, 9, TaskStatus.COMPLETED),
            task("now", "Deep work", 10, 11, TaskStatus.PENDING, "work"),
            task("later", "Team sync", 14, 15, TaskStatus.PENDING, "work"),
            task("cancelled", "Skipped", 12, 13, TaskStatus.CANCELLED)
        )

        val snapshot = WidgetTodaySnapshot.build(tasks, categories, now)

        assertEquals(1, snapshot.completedCount)
        assertEquals(3, snapshot.totalCount)
        assertNotNull(snapshot.hero)
        assertEquals("now", snapshot.hero!!.id)
        assertTrue(snapshot.hero!!.isActiveNow)
        assertEquals("10:00–11:00", snapshot.hero!!.timeRange)

        // Hero is excluded from list, cancelled is excluded, pending comes before completed
        assertEquals(2, snapshot.tasks.size)
        assertEquals("later", snapshot.tasks[0].id)
        assertEquals("#4F6AF5", snapshot.tasks[0].categoryColorHex)
        assertEquals("done", snapshot.tasks[1].id)
        assertTrue(snapshot.tasks[1].isCompleted)
    }

    @Test
    fun build_handlesEmptyDayGracefully() {
        val now = LocalDateTime.of(2026, 12, 24, 10, 0)
        val snapshot = WidgetTodaySnapshot.build(emptyList(), emptyList(), now)

        assertEquals(0, snapshot.completedCount)
        assertEquals(0, snapshot.totalCount)
        assertNull(snapshot.hero)
        assertTrue(snapshot.tasks.isEmpty())
    }
}
