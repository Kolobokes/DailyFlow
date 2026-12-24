package com.dailyflow.app.widget

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.util.ScheduleShiftHelper
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class WidgetTaskItem(
    val id: String,
    val title: String,
    val timeLabel: String,
    val isCompleted: Boolean,
    val categoryColorHex: String?
)

data class WidgetHeroItem(
    val id: String,
    val title: String,
    val timeRange: String,
    val isActiveNow: Boolean
)

data class WidgetTodaySnapshot(
    val date: LocalDate,
    val completedCount: Int,
    val totalCount: Int,
    val hero: WidgetHeroItem?,
    val tasks: List<WidgetTaskItem>
) {
    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun build(
            tasks: List<Task>,
            categories: List<Category>,
            now: LocalDateTime = LocalDateTime.now(),
            maxItems: Int = 6
        ): WidgetTodaySnapshot {
            val categoryColors = categories.associate { it.id to it.color }
            val activeTasks = tasks.filter { it.status != TaskStatus.CANCELLED }
            val completedCount = activeTasks.count { it.status == TaskStatus.COMPLETED }
            val totalCount = activeTasks.size

            val heroInfo = ScheduleShiftHelper.findHeroTask(activeTasks, now)
            val heroItem = heroInfo?.let { info ->
                val start = info.task.startDateTime?.format(timeFormatter).orEmpty()
                val end = info.task.endDateTime?.format(timeFormatter)
                val range = if (end != null) "$start–$end" else start
                WidgetHeroItem(
                    id = info.task.id,
                    title = info.task.title,
                    timeRange = range,
                    isActiveNow = info.isActiveNow
                )
            }

            val sortedItems = activeTasks
                .sortedWith(
                    compareBy<Task> { it.status == TaskStatus.COMPLETED }
                        .thenBy { it.startDateTime ?: LocalDateTime.MAX }
                        .thenBy { it.title }
                )
                .filter { heroItem == null || it.id != heroItem.id }
                .take(maxItems)
                .map { task ->
                    WidgetTaskItem(
                        id = task.id,
                        title = task.title,
                        timeLabel = task.startDateTime?.format(timeFormatter).orEmpty(),
                        isCompleted = task.status == TaskStatus.COMPLETED,
                        categoryColorHex = task.categoryId?.let { categoryColors[it] }
                    )
                }

            return WidgetTodaySnapshot(
                date = now.toLocalDate(),
                completedCount = completedCount,
                totalCount = totalCount,
                hero = heroItem,
                tasks = sortedItems
            )
        }
    }
}
