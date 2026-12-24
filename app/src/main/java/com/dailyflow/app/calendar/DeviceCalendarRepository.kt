package com.dailyflow.app.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceCalendarRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun getDeviceCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY
        )

        val result = mutableListOf<DeviceCalendar>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accNameIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_COLOR)
                val accessIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
                val primaryIdx = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val accName = if (accNameIdx >= 0) cursor.getString(accNameIdx).orEmpty() else ""
                    val accType = if (accTypeIdx >= 0) cursor.getString(accTypeIdx).orEmpty() else ""
                    val color = if (colorIdx >= 0) cursor.getInt(colorIdx) else DEFAULT_CALENDAR_COLOR
                    val access = if (accessIdx >= 0) cursor.getInt(accessIdx) else 0
                    val primary = if (primaryIdx >= 0) cursor.getInt(primaryIdx) == 1 else false

                    val isWritable = access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
                    result.add(
                        DeviceCalendar(
                            id = id,
                            displayName = name.ifBlank { accName.ifBlank { "Calendar #$id" } },
                            accountName = accName,
                            accountType = accType,
                            color = color,
                            isWritable = isWritable,
                            isPrimary = primary
                        )
                    )
                }
            }
        }

        result.sortedWith(
            compareByDescending<DeviceCalendar> { it.accountType == "com.google" }
                .thenByDescending { it.isWritable }
                .thenByDescending { it.isPrimary }
                .thenBy { it.accountName.lowercase() }
                .thenBy { it.displayName.lowercase() }
        )
    }

    suspend fun getEventsForDateRange(
        start: LocalDateTime,
        end: LocalDateTime,
        calendarIds: Set<Long>
    ): List<ExternalCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasReadPermission() || calendarIds.isEmpty()) return@withContext emptyList()

        val zone = ZoneId.systemDefault()
        // Query slightly wider window to safely capture all-day UTC events
        val queryStartMillis = start.minusDays(1).atZone(zone).toInstant().toEpochMilli()
        val queryEndMillis = end.plusDays(1).atZone(zone).toInstant().toEpochMilli()

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, queryStartMillis)
        ContentUris.appendId(uriBuilder, queryEndMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.STATUS
        )

        val targetDate = start.toLocalDate()
        val result = mutableListOf<ExternalCalendarEvent>()

        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val descIdx = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)
                val statusIdx = cursor.getColumnIndex(CalendarContract.Instances.STATUS)

                while (cursor.moveToNext()) {
                    val calId = if (calIdIdx >= 0) cursor.getLong(calIdIdx) else continue
                    if (calId !in calendarIds) continue

                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else CalendarContract.Events.STATUS_CONFIRMED
                    if (status == CalendarContract.Events.STATUS_CANCELED) continue

                    val eventId = if (eventIdIdx >= 0) cursor.getLong(eventIdIdx) else continue
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().trim() else ""
                    if (title.isEmpty()) continue

                    val beginMillis = if (beginIdx >= 0) cursor.getLong(beginIdx) else continue
                    val endMillis = if (endIdx >= 0) cursor.getLong(endIdx) else beginMillis + 3_600_000L
                    val isAllDay = if (allDayIdx >= 0) cursor.getInt(allDayIdx) == 1 else false

                    val eventStart: LocalDateTime
                    val eventEnd: LocalDateTime
                    if (isAllDay) {
                        val utcStartDate = Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        val utcEndDate = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        val coversTargetDay = !targetDate.isBefore(utcStartDate) && targetDate.isBefore(utcEndDate)
                        if (!coversTargetDay) continue
                        eventStart = targetDate.atStartOfDay()
                        eventEnd = targetDate.plusDays(1).atStartOfDay()
                    } else {
                        eventStart = Instant.ofEpochMilli(beginMillis).atZone(zone).toLocalDateTime()
                        eventEnd = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDateTime()
                            .let { if (it.isAfter(eventStart)) it else eventStart.plusMinutes(30) }
                        if (!eventEnd.isAfter(start) || !eventStart.isBefore(end)) continue
                    }

                    val calName = if (calNameIdx >= 0) cursor.getString(calNameIdx).orEmpty() else ""
                    val desc = if (descIdx >= 0) cursor.getString(descIdx) else null
                    val color = if (colorIdx >= 0) cursor.getInt(colorIdx) else DEFAULT_CALENDAR_COLOR

                    result.add(
                        ExternalCalendarEvent(
                            eventId = eventId,
                            calendarId = calId,
                            calendarName = calName,
                            title = title,
                            description = desc,
                            startDateTime = eventStart,
                            endDateTime = eventEnd,
                            isAllDay = isAllDay,
                            color = color
                        )
                    )
                }
            }
        }

        result.distinctBy { "${it.eventId}_${it.startDateTime}" }
    }

    suspend fun upsertEventForTask(
        calendarId: Long,
        existingEventId: Long?,
        title: String,
        description: String?,
        startDateTime: LocalDateTime,
        endDateTime: LocalDateTime?
    ): Long? = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext existingEventId

        val zone = ZoneId.systemDefault()
        val effectiveEnd = endDateTime
            ?.takeIf { it.isAfter(startDateTime) }
            ?: startDateTime.plusHours(1)

        val startMillis = startDateTime.atZone(zone).toInstant().toEpochMilli()
        val endMillis = effectiveEnd.atZone(zone).toInstant().toEpochMilli()

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, description.orEmpty())
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        if (existingEventId != null) {
            val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
            val updatedRows = runCatching {
                context.contentResolver.update(updateUri, values, null, null)
            }.getOrDefault(0)
            if (updatedRows > 0) {
                return@withContext existingEventId
            }
        }

        runCatching {
            val insertedUri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            insertedUri?.lastPathSegment?.toLongOrNull()
        }.getOrNull()
    }

    suspend fun deleteEvent(eventId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            val deleteUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(deleteUri, null, null) > 0
        }.getOrDefault(false)
    }

    companion object {
        private const val DEFAULT_CALENDAR_COLOR = 0xFF3F51B5.toInt()

        fun buildOpenEventIntent(eventId: Long): Intent {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            return Intent(Intent.ACTION_VIEW).setData(uri)
        }
    }
}
