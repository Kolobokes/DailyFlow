package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * Pure JVM helper for note-to-task conversion, checklist cleanup, and share formatting.
 */
object NoteActionsHelper {

    fun removeCompletedItems(items: List<ChecklistItem>): List<ChecklistItem> {
        return items.filterNot { it.isChecked }
    }

    /**
     * Case-insensitive search across note title, body content, checklist items, and #tags.
     */
    fun matchesSearch(note: Note, query: String): Boolean {
        val norm = query.trim().removePrefix("#").lowercase()
        if (norm.isEmpty()) return true
        if (note.title.lowercase().contains(norm)) return true
        if (!note.isChecklist && note.content.lowercase().contains(norm)) return true
        if (note.checklistItems?.any { it.text.lowercase().contains(norm) } == true) return true
        if (note.tags.any { it.lowercase().contains(norm) }) return true
        return false
    }

    fun partitionPinned(notes: List<Note>): Pair<List<Note>, List<Note>> {
        val pinned = notes.filter { it.isPinned }
        val others = notes.filterNot { it.isPinned }
        return pinned to others
    }

    fun buildNoteShareText(
        title: String,
        content: String,
        isChecklist: Boolean,
        checklistItems: List<ChecklistItem>,
        tags: List<String>,
        isRussian: Boolean
    ): String {
        val sb = StringBuilder()
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) {
            sb.append(cleanTitle)
        }

        if (isChecklist) {
            val cleanItems = SubtasksHelper.sanitize(checklistItems)
            if (cleanItems.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append("\n\n")
                cleanItems.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append("\n")
                    val mark = if (item.isChecked) "[x]" else "[ ]"
                    sb.append("$mark ${item.text}")
                }
            }
        } else {
            val cleanBody = content.trim()
            if (cleanBody.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append(cleanBody)
            }
        }

        if (tags.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n\n")
            sb.append(tags.joinToString(" ") { "#${it.removePrefix("#")}" })
        }

        return sb.toString().ifBlank { if (isRussian) "Заметка" else "Note" }
    }

    /**
     * Converts a Note into a scheduled [Task]:
     * - Checklist items transfer directly as task [Task.subtasks].
     * - Plain text transfers as [Task.description].
     * - Category and #tags are preserved.
     */
    fun buildTaskFromNote(
        title: String,
        content: String,
        isChecklist: Boolean,
        checklistItems: List<ChecklistItem>,
        categoryId: String?,
        tags: List<String>,
        noteDateTime: LocalDateTime?,
        defaultDurationMinutes: Int? = null,
        now: LocalDateTime = LocalDateTime.now(),
        fallbackTitle: String = "Задача из заметки"
    ): Task {
        val cleanTitle = title.trim().ifBlank { fallbackTitle }
        val targetDate = noteDateTime?.toLocalDate() ?: now.toLocalDate()
        val suggestedStartTime = if (targetDate == now.toLocalDate()) {
            LocalTime.of((now.hour + 1).coerceAtMost(23), 0)
        } else {
            LocalTime.of(9, 0)
        }
        val startDt = LocalDateTime.of(targetDate, suggestedStartTime)
        val duration = (defaultDurationMinutes ?: 60).coerceIn(15, 240).toLong()
        val endDt = startDt.plusMinutes(duration)

        val transferredSubtasks = if (isChecklist) {
            SubtasksHelper.sanitize(checklistItems)
                .map { it.copy(id = UUID.randomUUID().toString()) }
                .takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val transferredDescription = if (isChecklist) {
            null
        } else {
            content.trim().takeIf { it.isNotEmpty() }
        }

        return Task(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            description = transferredDescription,
            categoryId = categoryId,
            startDateTime = startDt,
            endDateTime = endDt,
            priority = Priority.MEDIUM,
            status = TaskStatus.PENDING,
            tags = TagParser.mergeTags(tags),
            subtasks = transferredSubtasks,
            createdAt = now,
            updatedAt = now
        )
    }
}
