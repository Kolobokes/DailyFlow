package com.dailyflow.app.widget

import com.dailyflow.app.calendar.CalendarSyncHelper
import com.dailyflow.app.calendar.ExternalCalendarEvent
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.ui.theme.CategoryVisualMath
import com.dailyflow.app.util.ScheduleShiftHelper
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class WidgetTaskItem(
    val id: String,
    val title: String,
    val timeLabel: String,
    val isCompleted: Boolean,
    val categoryColorHex: String?,
    val categoryEmoji: String? = null,
    val isExternalCalendarEvent: Boolean = false,
    val externalEventId: Long? = null,
    val externalColorInt: Int? = null
)

data class WidgetHeroItem(
    val id: String,
    val title: String,
    val timeRange: String,
    val isActiveNow: Boolean,
    val categoryEmoji: String? = null
)

data class WidgetTodaySnapshot(
    val date: LocalDate,
    val completedCount: Int,
    val totalCount: Int,
    val hero: WidgetHeroItem?,
    val tasks: List<WidgetTaskItem>
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun build(
            tasks: List<Task>,
            categories: List<Category>,
            now: LocalDateTime = LocalDateTime.now(),
            maxItems: Int = 8,
            externalEvents: List<ExternalCalendarEvent> = emptyList()
        ): WidgetTodaySnapshot {
            val categoryById = categories.associateBy { it.id }
            val activeTasks = tasks.filter { it.status != TaskStatus.CANCELLED }
            val completedCount = activeTasks.count { it.status == TaskStatus.COMPLETED }
            val totalCount = activeTasks.size

            val heroInfo = ScheduleShiftHelper.findHeroTask(activeTasks, now)
            val heroItem = heroInfo?.let { info ->
                val start = info.task.startDateTime?.format(timeFormatter).orEmpty()
                val end = info.task.endDateTime?.format(timeFormatter)
                val range = if (end != null) "$start–$end" else start
                val heroCat = info.task.categoryId?.let { categoryById[it] }
                WidgetHeroItem(
                    id = info.task.id,
                    title = info.task.title,
                    timeRange = range,
                    isActiveNow = info.isActiveNow,
                    categoryEmoji = CategoryVisualMath.extractEmoji(heroCat?.icon)
                )
            }

            val dedupedExternal = CalendarSyncHelper.filterVisibleExternalEvents(externalEvents, activeTasks)

            data class SortableRow(
                val isCompleted: Boolean,
                val sortTime: LocalDateTime,
                val item: WidgetTaskItem
            )

            val taskRows = activeTasks
                .filter { heroItem == null || it.id != heroItem.id }
                .map { task ->
                    SortableRow(
                        isCompleted = task.status == TaskStatus.COMPLETED,
                        sortTime = task.startDateTime ?: LocalDateTime.MAX,
                        item = WidgetTaskItem(
                            id = task.id,
                            title = task.title,
                            timeLabel = task.startDateTime?.format(timeFormatter).orEmpty(),
                            isCompleted = task.status == TaskStatus.COMPLETED,
                            categoryColorHex = task.categoryId?.let { categoryById[it]?.color },
                            categoryEmoji = task.categoryId?.let { CategoryVisualMath.extractEmoji(categoryById[it]?.icon) }
                        )
                    )
                }

            val calendarRows = dedupedExternal
                .filter { !it.isAllDay && it.endDateTime.isAfter(now.minusHours(1)) }
                .map { ev ->
                    SortableRow(
                        isCompleted = false,
                        sortTime = ev.startDateTime,
                        item = WidgetTaskItem(
                            id = "cal_${ev.eventId}_${ev.startDateTime}",
                            title = ev.title,
                            timeLabel = ev.startDateTime.format(timeFormatter),
                            isCompleted = false,
                            categoryColorHex = null,
                            isExternalCalendarEvent = true,
                            externalEventId = ev.eventId,
                            externalColorInt = ev.color
                        )
                    )
                }

            val mergedItems = (taskRows + calendarRows)
                .sortedWith(
                    compareBy<SortableRow> { it.isCompleted }
                        .thenBy { it.sortTime }
                        .thenBy { it.item.title }
                )
                .take(maxItems)
                .map { it.item }

            return WidgetTodaySnapshot(
                date = now.toLocalDate(),
                completedCount = completedCount,
                totalCount = totalCount,
                hero = heroItem,
                tasks = mergedItems
            )
        }
    }
}
