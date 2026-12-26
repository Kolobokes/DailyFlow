package com.dailyflow.app.widget

import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.ThemeMode
import com.dailyflow.app.ui.theme.ThemePalette
import com.dailyflow.app.ui.theme.WidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(0f, snapshot.progressFraction, 0.001f)
        assertNull(snapshot.hero)
        assertTrue(snapshot.tasks.isEmpty())
    }

    @Test
    fun build_mergesExternalCalendarEventsWithoutDuplicates() {
        val now = LocalDateTime.of(2026, 12, 24, 10, 0)
        val tasks = listOf(
            Task(
                id = "t1",
                title = "Linked meeting",
                startDateTime = LocalDateTime.of(2026, 12, 24, 10, 0),
                endDateTime = LocalDateTime.of(2026, 12, 24, 11, 0),
                externalCalendarId = 1L,
                externalCalendarEventId = 500L
            ),
            task("t2", "Evening wrap-up", 17, 18)
        )
        val external = listOf(
            ExternalCalendarEvent(
                eventId = 500L,
                calendarId = 1L,
                calendarName = "Work",
                title = "Linked meeting",
                description = null,
                startDateTime = LocalDateTime.of(2026, 12, 24, 10, 0),
                endDateTime = LocalDateTime.of(2026, 12, 24, 11, 0),
                isAllDay = false,
                color = 0xFF3F51B5.toInt()
            ),
            ExternalCalendarEvent(
                eventId = 501L,
                calendarId = 1L,
                calendarName = "Work",
                title = "Client call",
                description = null,
                startDateTime = LocalDateTime.of(2026, 12, 24, 13, 0),
                endDateTime = LocalDateTime.of(2026, 12, 24, 14, 0),
                isAllDay = false,
                color = 0xFF10B981.toInt()
            )
        )

        val snapshot = WidgetTodaySnapshot.build(tasks, emptyList(), now, externalEvents = external)

        assertEquals("t1", snapshot.hero?.id)
        assertEquals(2, snapshot.tasks.size)
        assertTrue(snapshot.tasks[0].isExternalCalendarEvent)
        assertEquals("Client call", snapshot.tasks[0].title)
        assertFalse(snapshot.tasks[1].isExternalCalendarEvent)
        assertEquals("t2", snapshot.tasks[1].id)
    }

    @Test
    fun widgetThemeResolver_respectsWidgetStyleAndOpacity() {
        val darkGlass = WidgetThemeResolver.resolve(
            AppearanceSettings(
                widgetStyle = WidgetStyle.GLASS_DARK,
                palette = ThemePalette.INDIGO_FLOW,
                widgetOpacity = 0.75f
            ),
            isSystemDark = false
        )
        assertTrue(darkGlass.isDark)

        val lightGlass = WidgetThemeResolver.resolve(
            AppearanceSettings(
                widgetStyle = WidgetStyle.GLASS_LIGHT,
                palette = ThemePalette.WARM_TERRACOTTA,
                widgetOpacity = 0.90f
            ),
            isSystemDark = true
        )
        assertFalse(lightGlass.isDark)

        val matchAppDark = WidgetThemeResolver.resolve(
            AppearanceSettings(
                widgetStyle = WidgetStyle.MATCH_APP,
                themeMode = ThemeMode.DARK,
                useAmoledDark = true
            ),
            isSystemDark = false
        )
        assertTrue(matchAppDark.isDark)
    }
}
