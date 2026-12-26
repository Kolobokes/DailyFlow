package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class CategoryBalanceAnalyticsTest {

    private val workCat = Category(
        id = "cat_work",
        name = "Работа",
        color = "#4F6AF5",
        icon = "work",
        defaultDurationMinutes = 60
    )
    private val healthCat = Category(
        id = "cat_health",
        name = "Здоровье",
        color = "#10B981",
        icon = "fitness_center",
        defaultDurationMinutes = 45
    )

    @Test
    fun compute_calculatesPlannedAndCompletedMinutesExcludingCancelled() {
        val base = LocalDateTime.of(2026, 12, 26, 9, 0)
        val tasks = listOf(
            Task(
                id = "1",
                title = "Глубокая работа",
                categoryId = workCat.id,
                startDateTime = base,
                endDateTime = base.plusMinutes(120),
                status = TaskStatus.COMPLETED
            ),
            Task(
                id = "2",
                title = "Отчёт",
                categoryId = workCat.id,
                startDateTime = base.plusHours(3),
                endDateTime = base.plusHours(4),
                status = TaskStatus.PENDING
            ),
            Task(
                id = "3",
                title = "Тренировка без интервала",
                categoryId = healthCat.id,
                status = TaskStatus.COMPLETED
            ),
            Task(
                id = "4",
                title = "Отменённая встреча",
                categoryId = workCat.id,
                startDateTime = base.plusHours(5),
                endDateTime = base.plusHours(6),
                status = TaskStatus.CANCELLED
            )
        )

        val summary = CategoryBalanceAnalytics.compute(
            tasks = tasks,
            categories = mapOf(workCat.id to workCat, healthCat.id to healthCat)
        )

        assertEquals(3, summary.totalTasks)
        assertEquals(2, summary.completedTasks)
        assertEquals(225L, summary.totalPlannedMinutes) // 120 + 60 + 45
        assertEquals(165L, summary.totalCompletedMinutes) // 120 + 45

        assertEquals(2, summary.slices.size)
        val top = summary.slices[0]
        assertEquals("cat_work", top.categoryId)
        assertEquals(180L, top.plannedMinutes)
        assertEquals(120L, top.completedMinutes)
        assertEquals(80f, top.percentByTime, 0.1f)

        val second = summary.slices[1]
        assertEquals("cat_health", second.categoryId)
        assertEquals(45L, second.plannedMinutes)
        assertEquals(45L, second.completedMinutes)
        assertEquals(20f, second.percentByTime, 0.1f)
    }

    @Test
    fun formatDuration_formatsRussianAndEnglishCleanly() {
        assertEquals("45м", CategoryBalanceAnalytics.formatDuration(45, isRussian = true))
        assertEquals("2ч", CategoryBalanceAnalytics.formatDuration(120, isRussian = true))
        assertEquals("2ч 30м", CategoryBalanceAnalytics.formatDuration(150, isRussian = true))

        assertEquals("45m", CategoryBalanceAnalytics.formatDuration(45, isRussian = false))
        assertEquals("2h", CategoryBalanceAnalytics.formatDuration(120, isRussian = false))
        assertEquals("2h 30m", CategoryBalanceAnalytics.formatDuration(150, isRussian = false))
    }
}
