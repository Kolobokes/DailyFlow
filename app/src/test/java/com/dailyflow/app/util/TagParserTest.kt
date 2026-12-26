package com.dailyflow.app.util

import com.dailyflow.app.data.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TagParserTest {

    @Test
    fun extract_parsesHashtagsAndDeduplicatesCaseInsensitively() {
        val res = TagParser.extract("Позвонить Анне #звонок #клиент #ЗВОНОК")
        assertEquals("Позвонить Анне", res.cleanedText)
        assertEquals(listOf("звонок", "клиент"), res.tags)
    }

    @Test
    fun extract_parsesSpokenRussianAndEnglishTagClauses() {
        val ru1 = TagParser.extract("Подготовить макет с тегом дизайн")
        assertEquals("Подготовить макет", ru1.cleanedText)
        assertEquals(listOf("дизайн"), ru1.tags)

        val ru2 = TagParser.extract("Созвон с командой теги офис и релиз")
        assertEquals("Созвон с командой", ru2.cleanedText)
        assertEquals(listOf("офис", "релиз"), ru2.tags)

        val en = TagParser.extract("Review PR with tags backend and urgent")
        assertEquals("Review PR", en.cleanedText)
        assertEquals(listOf("backend", "urgent"), en.tags)
    }

    @Test
    fun quickAddParser_separatesCategoryHashtagFromRegularTags() {
        val starterRu = DefaultCategories.buildStarterPack(isRussian = true)
        val parsed = QuickAddParser.parse(
            input = "Обсудить макет завтра в 14:00 #работа #звонок #клиент",
            referenceDate = LocalDate.of(2026, 12, 26),
            categories = starterRu
        )
        assertEquals("Обсудить макет", parsed.cleanTitle)
        assertEquals("starter_work", parsed.detectedCategoryId)
        assertEquals(listOf("звонок", "клиент"), parsed.detectedTags)
    }

    @Test
    fun collectSuggestions_ordersByFrequencyAndNormalizes() {
        assertNull(TagParser.normalizeTag("a"))
        assertEquals("звонок", TagParser.normalizeTag("#звонок"))

        val suggestions = TagParser.collectSuggestions(
            listOf(
                listOf("звонок", "офис"),
                listOf("звонок", "клиент"),
                listOf("ОФИС", "звонок")
            )
        )
        assertEquals(listOf("звонок", "офис", "клиент"), suggestions)
    }
}
