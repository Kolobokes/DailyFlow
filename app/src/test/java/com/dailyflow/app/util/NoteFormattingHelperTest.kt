package com.dailyflow.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NoteFormattingHelperTest {

    @Test
    fun wrapSelection_wrapsAndUnwrapsSelectedText() {
        val wrapped = NoteFormattingHelper.wrapSelection("Hello world", 6, 11, "**")
        assertEquals("Hello **world**", wrapped.text)
        assertEquals(8, wrapped.selectionStart)
        assertEquals(13, wrapped.selectionEnd)

        val unwrapped = NoteFormattingHelper.wrapSelection("Hello **world**", 6, 15, "**")
        assertEquals("Hello world", unwrapped.text)
        assertEquals(6, unwrapped.selectionStart)
        assertEquals(11, unwrapped.selectionEnd)
    }

    @Test
    fun wrapSelection_emptySelectionPlacesCursorInsideMarkers() {
        val edit = NoteFormattingHelper.wrapSelection("Note ", 5, 5, "**")
        assertEquals("Note ****", edit.text)
        assertEquals(7, edit.selectionStart)
        assertEquals(7, edit.selectionEnd)
    }

    @Test
    fun toggleLinePrefix_addsAndRemovesPrefixOnCurrentLine() {
        val added = NoteFormattingHelper.toggleLinePrefix("First\nSecond line\nThird", 10, "• ")
        assertEquals("First\n• Second line\nThird", added.text)
        assertEquals(12, added.selectionStart)

        val removed = NoteFormattingHelper.toggleLinePrefix(added.text, added.selectionStart, "• ")
        assertEquals("First\nSecond line\nThird", removed.text)
        assertEquals(10, removed.selectionStart)
    }

    @Test
    fun insertTimestampAndDivider_produceCleanFormatting() {
        val now = LocalDateTime.of(2026, 12, 27, 14, 35)
        val ts = NoteFormattingHelper.insertTimestamp("Call", 4, now)
        assertEquals("Call [14:35] ", ts.text)
        assertEquals(ts.text.length, ts.selectionStart)

        val div = NoteFormattingHelper.insertDivider("Line one", 8)
        assertEquals("Line one\n───\n", div.text)
        assertEquals(div.text.length, div.selectionStart)
    }

    @Test
    fun extractLinks_detectsUrlEmailPhoneAndIgnoresDates() {
        val text = """
            Встреча 27.12.2026 по ссылке https://meet.google.com/abc-defg-hij.
            Запасной сайт www.dailyflow.app, почта team@dailyflow.app
            Телефон курьера: +7 (999) 123-45-67
        """.trimIndent()

        val links = NoteFormattingHelper.extractLinks(text)
        assertEquals(4, links.size)

        val urls = links.filter { it.type == DetectedLinkType.URL }
        assertEquals(2, urls.size)
        assertEquals("https://meet.google.com/abc-defg-hij", urls[0].uri)
        assertEquals("https://www.dailyflow.app", urls[1].uri)

        val emails = links.filter { it.type == DetectedLinkType.EMAIL }
        assertEquals(1, emails.size)
        assertEquals("mailto:team@dailyflow.app", emails[0].uri)

        val phones = links.filter { it.type == DetectedLinkType.PHONE }
        assertEquals(1, phones.size)
        assertEquals("tel:+79991234567", phones[0].uri)
        assertFalse(phones.any { it.label.contains("27.12.2026") })
    }

    @Test
    fun buildTemplates_returnsFourLocalizedTemplatesInRuAndEn() {
        val now = LocalDateTime.of(2026, 12, 27, 10, 0)
        val ru = NoteFormattingHelper.buildTemplates(isRussian = true, now = now)
        val en = NoteFormattingHelper.buildTemplates(isRussian = false, now = now)

        assertEquals(4, ru.size)
        assertEquals(4, en.size)
        assertTrue(ru.first().title.contains("27.12.2026"))
        assertTrue(en.first().title.contains("27.12.2026"))

        val ruShopping = ru.first { it.id == "tpl_shopping" }
        assertTrue(ruShopping.isChecklist)
        assertEquals(3, ruShopping.checklistItems.size)
        assertEquals("покупки", ruShopping.defaultTag)
    }
}
