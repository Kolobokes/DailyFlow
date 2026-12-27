package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class SubtaskProgress(
    val completed: Int,
    val total: Int
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    val hasItems: Boolean
        get() = total > 0
}

/**
 * Pure JVM helper for task subtasks progress, sanitization, and share-text formatting.
 */
object SubtasksHelper {

    fun sanitize(items: List<ChecklistItem>?): List<ChecklistItem> {
        if (items.isNullOrEmpty()) return emptyList()
        return items.mapNotNull { item ->
            val trimmed = item.text.trim()
            if (trimmed.isEmpty()) {
                null
            } else {
                item.copy(
                    id = item.id.ifBlank { UUID.randomUUID().toString() },
                    text = trimmed
                )
            }
        }
    }

    fun progress(items: List<ChecklistItem>?): SubtaskProgress {
        val valid = sanitize(items)
        if (valid.isEmpty()) return SubtaskProgress(0, 0)
        val done = valid.count { it.isChecked }
        return SubtaskProgress(completed = done, total = valid.size)
    }

    fun buildTaskShareText(
        title: String,
        description: String?,
        startDateTime: LocalDateTime?,
        endDateTime: LocalDateTime?,
        subtasks: List<ChecklistItem>?,
        tags: List<String>,
        isRussian: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(title.trim())

        if (startDateTime != null) {
            val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
            val timePart = if (endDateTime != null) {
                "${startDateTime.format(timeFmt)}–${endDateTime.format(timeFmt)}"
            } else {
                startDateTime.format(timeFmt)
            }
            sb.append("\n")
            sb.append(if (isRussian) "Время: " else "Time: ")
            sb.append("${startDateTime.format(dateFmt)} · $timePart")
        }

        val cleanDesc = description?.trim().orEmpty()
        if (cleanDesc.isNotEmpty()) {
            sb.append("\n\n").append(cleanDesc)
        }

        val validSubtasks = sanitize(subtasks)
        if (validSubtasks.isNotEmpty()) {
            sb.append("\n\n")
            sb.append(if (isRussian) "Шаги:" else "Subtasks:")
            validSubtasks.forEach { step ->
                val mark = if (step.isChecked) "[x]" else "[ ]"
                sb.append("\n$mark ${step.text}")
            }
        }

        if (tags.isNotEmpty()) {
            sb.append("\n\n")
            sb.append(tags.joinToString(" ") { "#${it.removePrefix("#")}" })
        }

        return sb.toString().trim()
    }
}
