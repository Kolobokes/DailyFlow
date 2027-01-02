package com.dailyflow.app.util

import com.dailyflow.app.data.model.Priority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

data class QuickAddTaskDraft(
    val title: String,
    val description: String?,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val categoryId: String?,
    val priority: Priority,
    val reminderEnabled: Boolean,
    val reminderMinutes: Int?,
    val externalCalendarId: Long?,
    val tags: List<String>
)

data class QuickAddNoteDraft(
    val title: String,
    val content: String,
    val categoryId: String?,
    val dateTime: LocalDateTime?,
    val isChecklist: Boolean,
    val tags: List<String>
)

/**
 * In-memory one-shot handoff holder for transferring entered QuickAdd fields into
 * full TaskDetailScreen / NoteDetailScreen without losing any data.
 */
@Singleton
class QuickAddDraftHolder @Inject constructor() {

    @Volatile
    private var pendingTaskDraft: QuickAddTaskDraft? = null

    @Volatile
    private var pendingNoteDraft: QuickAddNoteDraft? = null

    fun setTaskDraft(draft: QuickAddTaskDraft) {
        pendingTaskDraft = draft
    }

    fun consumeTaskDraft(): QuickAddTaskDraft? {
        val draft = pendingTaskDraft
        pendingTaskDraft = null
        return draft
    }

    fun setNoteDraft(draft: QuickAddNoteDraft) {
        pendingNoteDraft = draft
    }

    fun consumeNoteDraft(): QuickAddNoteDraft? {
        val draft = pendingNoteDraft
        pendingNoteDraft = null
        return draft
    }
}
