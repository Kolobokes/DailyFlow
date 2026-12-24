package com.dailyflow.app.calendar

import com.dailyflow.app.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class CalendarSyncHelperTest {

    private fun event(
        eventId: Long,
        title: String,
        hour: Int,
        isAllDay: Boolean = false
    ): ExternalCalendarEvent = ExternalCalendarEvent(
        eventId = eventId,
        calendarId = 1L,
        calendarName = "Work",
        title = title,
        description = null,
        startDateTime = LocalDateTime.of(2026, 12, 24, hour, 0),
        endDateTime = LocalDateTime.of(2026, 12, 24, hour + 1, 0),
        isAllDay = isAllDay,
        color = 0xFF3F51B5.toInt()
    )

    @Test
    fun filterVisibleExternalEvents_removesEventsAlreadyLinkedToTasks() {
        val events = listOf(
            event(101L, "Synced task meeting", 10),
            event(102L, "External boss call", 14)
        )
        val tasks = listOf(
            Task(
                id = "t1",
                title = "Synced task meeting",
                externalCalendarId = 1L,
                externalCalendarEventId = 101L
            )
        )

        val visible = CalendarSyncHelper.filterVisibleExternalEvents(events, tasks)

        assertEquals(1, visible.size)
        assertEquals(102L, visible.first().eventId)
    }

    @Test
    fun splitAllDayAndTimedEvents_separatesAndSortsCleanly() {
        val events = listOf(
            event(1L, "Afternoon sync", 15, isAllDay = false),
            event(2L, "Holiday", 0, isAllDay = true),
            event(3L, "Morning standup", 9, isAllDay = false),
            event(4L, "Birthday", 0, isAllDay = true)
        )

        val (allDay, timed) = CalendarSyncHelper.splitAllDayAndTimedEvents(events)

        assertEquals(listOf("Birthday", "Holiday"), allDay.map { it.title })
        assertEquals(listOf("Morning standup", "Afternoon sync"), timed.map { it.title })
    }
}
