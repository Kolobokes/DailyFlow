package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NoteActionsHelperTest {

    @Test
    fun buildTaskFromNote_transfersChecklistToSubtasksAndPreservesMetadata() {
        val now = LocalDateTime.of(2026, 12, 27, 10, 15)
        val items = listOf(
            ChecklistItem("1", "Молоко", true),
            ChecklistItem("2", "Хлеб", false)
        )
        val task = NoteActionsHelper.buildTaskFromNote(
            title = "Покупки к ужину",
            content = "",
            isChecklist = true,
            checklistItems = items,
            categoryId = "starter_shopping",
            tags = listOf("дом", "вечер"),
            noteDateTime = null,
            defaultDurationMinutes = 45,
            now = now
        )

        assertEquals("Покупки к ужину", task.title)
        assertNull(task.description)
        assertEquals("starter_shopping", task.categoryId)
        assertEquals(listOf("дом", "вечер"), task.tags)
        assertEquals(2, task.subtasks?.size)
        assertEquals(LocalDateTime.of(2026, 12, 27, 11, 0), task.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 27, 11, 45), task.endDateTime)
    }

    @Test
    fun buildTaskFromNote_transfersPlainTextToDescription() {
        val now = LocalDateTime.of(2026, 12, 27, 10, 0)
        val tomorrow = now.plusDays(1)
        val task = NoteActionsHelper.buildTaskFromNote(
            title = "Идея презентации",
            content = "Добавить график баланса времени",
            isChecklist = false,
            checklistItems = emptyList(),
            categoryId = "starter_work",
            tags = listOf("релиз"),
            noteDateTime = tomorrow,
            now = now
        )

        assertEquals("Добавить график баланса времени", task.description)
        assertNull(task.subtasks)
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 0), task.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 28, 10, 0), task.endDateTime)
    }

    @Test
    fun removeCompletedItemsAndShareFormatting_workCleanly() {
        val items = listOf(
            ChecklistItem("1", "Сделано", true),
            ChecklistItem("2", "Осталось", false)
        )
        val remaining = NoteActionsHelper.removeCompletedItems(items)
        assertEquals(1, remaining.size)
        assertEquals("Осталось", remaining.first().text)

        val shared = NoteActionsHelper.buildNoteShareText(
            title = "Список",
            content = "",
            isChecklist = true,
            checklistItems = items,
            tags = listOf("покупки"),
            isRussian = true
        )
        assertTrue(shared.contains("[x] Сделано"))
        assertTrue(shared.contains("[ ] Осталось"))
        assertTrue(shared.contains("#покупки"))
    }

    @Test
    fun matchesSearchAndPartitionPinned_searchesTitleBodyChecklistAndTags() {
        val pinnedNote = Note(
            id = "n1",
            title = "Пароли Wi-Fi",
            content = "Гостевая сеть 1234",
            tags = listOf("дом", "важное"),
            isPinned = true
        )
        val checklistNote = Note(
            id = "n2",
            title = "Покупки",
            content = "",
            isChecklist = true,
            checklistItems = listOf(ChecklistItem("1", "Авокадо", false)),
            isPinned = false
        )

        assertTrue(NoteActionsHelper.matchesSearch(pinnedNote, "wi-fi"))
        assertTrue(NoteActionsHelper.matchesSearch(pinnedNote, "гостевая"))
        assertTrue(NoteActionsHelper.matchesSearch(pinnedNote, "#важное"))
        assertTrue(NoteActionsHelper.matchesSearch(checklistNote, "авокадо"))
        assertFalse(NoteActionsHelper.matchesSearch(checklistNote, "пароль"))

        val (pinned, others) = NoteActionsHelper.partitionPinned(listOf(checklistNote, pinnedNote))
        assertEquals(listOf("n1"), pinned.map { it.id })
        assertEquals(listOf("n2"), others.map { it.id })
    }
}
