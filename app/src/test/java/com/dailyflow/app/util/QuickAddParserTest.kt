package com.dailyflow.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class QuickAddParserTest {

    private val refDate = LocalDate.of(2026, 12, 24)

    @Test
    fun parse_russianTomorrowWithTimeAndDuration() {
        val res = QuickAddParser.parse("Созвон с командой завтра в 15:30 1.5ч", refDate)

        assertEquals("Созвон с командой", res.cleanTitle)
        assertEquals(refDate.plusDays(1), res.detectedDate)
        assertEquals(LocalTime.of(15, 30), res.detectedTime)
        assertEquals(90, res.detectedDurationMinutes)
        assertTrue(res.hasAnyDetection)
    }

    @Test
    fun parse_dayAfterTomorrowAndMinutes() {
        val res = QuickAddParser.parse("Позвонить врачу послезавтра 09:15 30мин", refDate)

        assertEquals("Позвонить врачу", res.cleanTitle)
        assertEquals(refDate.plusDays(2), res.detectedDate)
        assertEquals(LocalTime.of(9, 15), res.detectedTime)
        assertEquals(30, res.detectedDurationMinutes)
    }

    @Test
    fun parse_englishQuickInput() {
        val res = QuickAddParser.parse("Prepare release notes tomorrow at 11:00 2h", refDate)

        assertEquals("Prepare release notes", res.cleanTitle)
        assertEquals(refDate.plusDays(1), res.detectedDate)
        assertEquals(LocalTime.of(11, 0), res.detectedTime)
        assertEquals(120, res.detectedDurationMinutes)
    }

    @Test
    fun parse_plainTitleWithoutKeywords() {
        val res = QuickAddParser.parse("Купить кофе", refDate)

        assertEquals("Купить кофе", res.cleanTitle)
        assertNull(res.detectedDate)
        assertNull(res.detectedTime)
        assertNull(res.detectedDurationMinutes)
        assertFalse(res.hasAnyDetection)
    }
}
