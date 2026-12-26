package com.dailyflow.app.util

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.Duration

data class CategoryTimeSlice(
    val categoryId: String?,
    val name: String,
    val color: String?,
    val icon: String?,
    val count: Int,
    val completedCount: Int,
    val plannedMinutes: Long,
    val completedMinutes: Long,
    val percentByCount: Float,
    val percentByTime: Float
)

data class CategoryBalanceSummary(
    val totalTasks: Int,
    val completedTasks: Int,
    val totalPlannedMinutes: Long,
    val totalCompletedMinutes: Long,
    val slices: List<CategoryTimeSlice>
)

/**
 * Pure JVM analytics calculator for category task counts and time balance (planned vs completed).
 */
object CategoryBalanceAnalytics {

    const val DEFAULT_FALLBACK_DURATION_MINUTES = 30L
    private const val MAX_SINGLE_TASK_MINUTES = 720L

    fun estimateTaskMinutes(task: Task, category: Category?): Long {
        val start = task.startDateTime
        val end = task.endDateTime
        if (start != null && end != null && end.isAfter(start)) {
            val mins = Duration.between(start, end).toMinutes()
            if (mins > 0L) {
                return mins.coerceIn(5L, MAX_SINGLE_TASK_MINUTES)
            }
        }
        val catDefault = category?.defaultDurationMinutes?.toLong()
        if (catDefault != null && catDefault > 0L) {
            return catDefault.coerceIn(5L, MAX_SINGLE_TASK_MINUTES)
        }
        return DEFAULT_FALLBACK_DURATION_MINUTES
    }

    fun compute(
        tasks: List<Task>,
        categories: Map<String, Category>,
        uncategorizedLabel: String = "Без категории"
    ): CategoryBalanceSummary {
        val relevant = tasks.filter { it.status != TaskStatus.CANCELLED }
        if (relevant.isEmpty()) {
            return CategoryBalanceSummary(
                totalTasks = 0,
                completedTasks = 0,
                totalPlannedMinutes = 0L,
                totalCompletedMinutes = 0L,
                slices = emptyList()
            )
        }

        val grouped = relevant.groupBy { it.categoryId }
        val totalTasks = relevant.size
        val completedTasks = relevant.count { it.status == TaskStatus.COMPLETED }

        data class RawBucket(
            val categoryId: String?,
            val category: Category?,
            val count: Int,
            val completedCount: Int,
            val plannedMinutes: Long,
            val completedMinutes: Long
        )

        val buckets = grouped.map { (catId, items) ->
            val category = catId?.let { categories[it] }
            var planned = 0L
            var completed = 0L
            var doneCount = 0
            for (task in items) {
                val mins = estimateTaskMinutes(task, category)
                planned += mins
                if (task.status == TaskStatus.COMPLETED) {
                    completed += mins
                    doneCount++
                }
            }
            RawBucket(
                categoryId = catId,
                category = category,
                count = items.size,
                completedCount = doneCount,
                plannedMinutes = planned,
                completedMinutes = completed
            )
        }

        val totalPlanned = buckets.sumOf { it.plannedMinutes }
        val totalCompleted = buckets.sumOf { it.completedMinutes }

        val slices = buckets.map { b ->
            val pctCount = ((b.count.toFloat() / totalTasks.toFloat()) * 100f).coerceIn(0f, 100f)
            val pctTime = if (totalPlanned > 0L) {
                ((b.plannedMinutes.toFloat() / totalPlanned.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                pctCount
            }
            CategoryTimeSlice(
                categoryId = b.categoryId,
                name = b.category?.name ?: uncategorizedLabel,
                color = b.category?.color,
                icon = b.category?.icon,
                count = b.count,
                completedCount = b.completedCount,
                plannedMinutes = b.plannedMinutes,
                completedMinutes = b.completedMinutes,
                percentByCount = pctCount,
                percentByTime = pctTime
            )
        }.sortedByDescending { it.plannedMinutes }

        return CategoryBalanceSummary(
            totalTasks = totalTasks,
            completedTasks = completedTasks,
            totalPlannedMinutes = totalPlanned,
            totalCompletedMinutes = totalCompleted,
            slices = slices
        )
    }

    fun formatDuration(minutes: Long, isRussian: Boolean): String {
        val safe = minutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val mins = safe % 60L
        val hUnit = if (isRussian) "ч" else "h"
        val mUnit = if (isRussian) "м" else "m"
        return when {
            hours > 0L && mins > 0L -> "${hours}$hUnit ${mins}$mUnit"
            hours > 0L -> "${hours}$hUnit"
            else -> "${mins}$mUnit"
        }
    }
}
