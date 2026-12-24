package com.dailyflow.app.calendar

import com.dailyflow.app.data.model.Task

object CalendarSyncHelper {

    /**
     * Filters out external calendar events that are already represented by a DailyFlow task
     * via [Task.externalCalendarEventId] so the timeline never shows duplicates.
     */
    fun filterVisibleExternalEvents(
        events: List<ExternalCalendarEvent>,
        tasks: List<Task>
    ): List<ExternalCalendarEvent> {
        val linkedEventIds = tasks.mapNotNull { it.externalCalendarEventId }.toSet()
        if (linkedEventIds.isEmpty()) return events
        return events.filterNot { it.eventId in linkedEventIds }
    }

    /**
     * Splits events into (allDayEvents, timedEvents) preserving chronological order.
     */
    fun splitAllDayAndTimedEvents(
        events: List<ExternalCalendarEvent>
    ): Pair<List<ExternalCalendarEvent>, List<ExternalCalendarEvent>> {
        val allDay = events.filter { it.isAllDay }.sortedBy { it.title }
        val timed = events.filterNot { it.isAllDay }.sortedBy { it.startDateTime }
        return allDay to timed
    }
}
