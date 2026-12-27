package com.dailyflow.app.util

import com.dailyflow.app.data.model.ChecklistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SubtasksHelperTest {

    @Test
    fun sanitizeAndProgress_dropsBlanksAndComputesFraction() {
        val raw = listOf(
            ChecklistItem("1", "  Дизайн  ", true),
            ChecklistItem("2", "   ", false),
            ChecklistItem("3", "Верстка", false),
            ChecklistItem("", "Тесты", true)
        )
        val clean = SubtasksHelper.sanitize(raw)
        assertEquals(3, clean.size)
        assertEquals("Дизайн", clean[0].text)
        assertTrue(clean[2].id.isNotBlank())

        val progress = SubtasksHelper.progress(raw)
        assertEquals(2, progress.completed)
        assertEquals(3, progress.total)
        assertEquals(2f / 3f, progress.fraction, 0.01f)
        assertTrue(progress.hasItems)

        assertFalse(SubtasksHelper.progress(emptyList()).hasItems)
    }

    @Test
    fun buildTaskShareText_formatsRussianAndEnglishCleanly() {
        val start = LocalDateTime.of(2026, 12, 27, 10, 0)
        val end = LocalDateTime.of(2026, 12, 27, 11, 30)
        val steps = listOf(
            ChecklistItem("1", "Слайды", true),
            ChecklistItem("2", "Созвон", false)
        )

        val ru = SubtasksHelper.buildTaskShareText(
            title = "Презентация релиза",
            description = "Обсудить ключевые фичи",
            startDateTime = start,
            endDateTime = end,
            subtasks = steps,
            tags = listOf("работа", "релиз"),
            isRussian = true
        )
        assertTrue(ru.contains("Презентация релиза"))
        assertTrue(ru.contains("27.12.2026 · 10:00–11:30"))
        assertTrue(ru.contains("[x] Слайды"))
        assertTrue(ru.contains("[ ] Созвон"))
        assertTrue(ru.contains("#работа #релиз"))
    }
}
