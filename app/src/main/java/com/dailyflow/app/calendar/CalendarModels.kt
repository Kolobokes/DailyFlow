package com.dailyflow.app.calendar

import java.time.LocalDateTime

data class DeviceCalendar(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val isWritable: Boolean,
    val isPrimary: Boolean
)

data class ExternalCalendarEvent(
    val eventId: Long,
    val calendarId: Long,
    val calendarName: String,
    val title: String,
    val description: String?,
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val isAllDay: Boolean,
    val color: Int
)

data class CalendarSyncSettings(
    val isEnabled: Boolean = false,
    val selectedCalendarIds: Set<Long> = emptySet(),
    val defaultExportCalendarId: Long? = null
)
