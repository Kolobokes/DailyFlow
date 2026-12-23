package com.dailyflow.app.util

import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

data class HeroTaskInfo(
    val task: Task,
    val isActiveNow: Boolean,
    val progressFraction: Float,
    val remainingMinutes: Long,
    val startsInMinutes: Long
)

object ScheduleShiftHelper {

    fun findHeroTask(tasks: List<Task>, now: LocalDateTime): HeroTaskInfo? {
        val pendingTimed = tasks
            .filter { it.status == TaskStatus.PENDING && it.startDateTime != null }
            .sortedBy { it.startDateTime }

        val activeTask = pendingTimed.firstOrNull { task ->
            val start = task.startDateTime ?: return@firstOrNull false
            val end = task.endDateTime ?: start.plusHours(1)
            !now.isBefore(start) && now.isBefore(end)
        }

        if (activeTask != null) {
            val start = activeTask.startDateTime!!
            val end = activeTask.endDateTime ?: start.plusHours(1)
            val totalMinutes = Duration.between(start, end).toMinutes().coerceAtLeast(1)
            val elapsedMinutes = Duration.between(start, now).toMinutes().coerceIn(0, totalMinutes)
            val remainingMinutes = (totalMinutes - elapsedMinutes).coerceAtLeast(1)
            val progress = (elapsedMinutes.toFloat() / totalMinutes.toFloat()).coerceIn(0f, 1f)
            return HeroTaskInfo(
                task = activeTask,
                isActiveNow = true,
                progressFraction = progress,
                remainingMinutes = remainingMinutes,
                startsInMinutes = 0L
            )
        }

        val nextTask = pendingTimed.firstOrNull { task ->
            val start = task.startDateTime ?: return@firstOrNull false
            start.isAfter(now)
        } ?: return null

        val start = nextTask.startDateTime!!
        val startsIn = Duration.between(now, start).toMinutes().coerceAtLeast(1)
        return HeroTaskInfo(
            task = nextTask,
            isActiveNow = false,
            progressFraction = 0f,
            remainingMinutes = 0L,
            startsInMinutes = startsIn
        )
    }

    /**
     * Shifts the anchor task forward by [shiftMinutes] and cascades forward any subsequent
     * pending tasks on the same day that would overlap with the shifted block.
     */
    fun computeScheduleShift(
        tasks: List<Task>,
        anchorTaskId: String,
        shiftMinutes: Long = 15L,
        now: LocalDateTime = LocalDateTime.now()
    ): List<Task> {
        if (shiftMinutes <= 0L) return emptyList()
        val anchor = tasks.firstOrNull { it.id == anchorTaskId } ?: return emptyList()
        val anchorStart = anchor.startDateTime ?: return emptyList()
        if (anchor.status != TaskStatus.PENDING) return emptyList()

        val dayEndLimit = LocalDateTime.of(anchorStart.toLocalDate(), LocalTime.of(23, 59))
        val anchorDuration = anchor.endDateTime
            ?.let { Duration.between(anchorStart, it).toMinutes().coerceAtLeast(15L) }
            ?: 60L

        val shiftedAnchorStart = anchorStart.plusMinutes(shiftMinutes)
            .let { if (it.isAfter(dayEndLimit.minusMinutes(15))) dayEndLimit.minusMinutes(15) else it }
        val shiftedAnchorEnd = shiftedAnchorStart.plusMinutes(anchorDuration)
            .let { if (it.isAfter(dayEndLimit)) dayEndLimit else it }

        val updated = mutableListOf<Task>()
        val shiftedAnchor = anchor.copy(
            startDateTime = shiftedAnchorStart,
            endDateTime = if (anchor.endDateTime != null) shiftedAnchorEnd else null,
            updatedAt = now
        )
        updated.add(shiftedAnchor)

        var frontierEnd = shiftedAnchorEnd

        val followingTasks = tasks
            .filter {
                it.id != anchor.id &&
                    it.status == TaskStatus.PENDING &&
                    it.startDateTime != null &&
                    it.startDateTime.toLocalDate() == anchorStart.toLocalDate() &&
                    !it.startDateTime.isBefore(anchorStart)
            }
            .sortedBy { it.startDateTime }

        for (candidate in followingTasks) {
            val candStart = candidate.startDateTime ?: continue
            if (candStart.isBefore(frontierEnd)) {
                val candDuration = candidate.endDateTime
                    ?.let { Duration.between(candStart, it).toMinutes().coerceAtLeast(15L) }
                    ?: 60L
                val newStart = frontierEnd
                    .let { if (it.isAfter(dayEndLimit.minusMinutes(15))) dayEndLimit.minusMinutes(15) else it }
                val newEnd = newStart.plusMinutes(candDuration)
                    .let { if (it.isAfter(dayEndLimit)) dayEndLimit else it }
                updated.add(
                    candidate.copy(
                        startDateTime = newStart,
                        endDateTime = if (candidate.endDateTime != null) newEnd else null,
                        updatedAt = now
                    )
                )
                frontierEnd = newEnd
            } else {
                break
            }
        }

        return updated
    }
}
