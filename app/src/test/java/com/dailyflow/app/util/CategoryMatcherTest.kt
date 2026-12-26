package com.dailyflow.app.util

import com.dailyflow.app.data.DefaultCategories
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.focus.FocusSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CategoryMatcherTest {

    private val starterRu = DefaultCategories.buildStarterPack(isRussian = true)

    @Test
    fun match_explicitHashtagMatchesAndCleansTitle() {
        val res = CategoryMatcher.match("Подготовить отчёт #работа #квартал", starterRu)
        assertEquals("starter_work", res.category?.id)
        assertTrue(res.matchedExplicitly)
        assertEquals("Подготовить отчёт #квартал", res.cleanedText)
        assertEquals(listOf("квартал"), res.unmatchedHashtags)
    }

    @Test
    fun match_spokenCategoryPhraseMatchesAndCleansTitle() {
        val res = CategoryMatcher.match("Записаться к стоматологу категория Здоровье", starterRu)
        assertEquals("starter_health", res.category?.id)
        assertTrue(res.matchedExplicitly)
        assertEquals("Записаться к стоматологу", res.cleanedText)
    }

    @Test
    fun match_customUserKeywordsTakePriorityAndPreserveTitle() {
        val dogCategory = Category(
            id = "cat_dog",
            name = "Питомец",
            color = "#F97316",
            icon = "pets",
            keywords = "ветклиника, корм, прогулка с собакой"
        )
        val res = CategoryMatcher.match("Купить корм для Марса", starterRu + dogCategory)
        assertEquals("cat_dog", res.category?.id)
        assertFalse(res.matchedExplicitly)
        assertEquals("Купить корм для Марса", res.cleanedText)
    }

    @Test
    fun match_builtinSynonymsResolveRussianAndEnglishCategories() {
        val res1 = CategoryMatcher.match("Созвон с клиентом по релизу", starterRu)
        assertEquals("starter_work", res1.category?.id)
        assertFalse(res1.matchedExplicitly)

        val res2 = CategoryMatcher.match("Купить молоко и хлеб", starterRu)
        assertEquals("starter_shopping", res2.category?.id)

        val starterEn = DefaultCategories.buildStarterPack(isRussian = false)
        val res3 = CategoryMatcher.match("Evening gym workout", starterEn)
        assertEquals("starter_health", res3.category?.id)
    }

    @Test
    fun quickAddParser_detectsCategoryHashtagAlongWithDateAndTime() {
        val refDate = LocalDate.of(2026, 12, 26)
        val parsed = QuickAddParser.parse(
            input = "Презентация клиенту завтра в 14:30 #работа",
            referenceDate = refDate,
            categories = starterRu
        )
        assertEquals("Презентация клиенту", parsed.cleanTitle)
        assertEquals(refDate.plusDays(1), parsed.detectedDate)
        assertEquals(LocalTime.of(14, 30), parsed.detectedTime)
        assertEquals("starter_work", parsed.detectedCategoryId)
        assertEquals("Работа", parsed.detectedCategoryName)
        assertTrue(parsed.matchedCategoryExplicitly)
    }

    @Test
    fun focusState_usesCategoryDefaultDurationWhenTaskHasNoTimeRange() {
        val cat = Category(
            id = "cat_study",
            name = "Учёба",
            color = "#EC4899",
            icon = "education",
            defaultDurationMinutes = 45
        )
        val unscheduledTask = Task(id = "t1", title = "Урок английского", categoryId = cat.id)
        assertEquals(45, FocusSessionState.defaultDurationMinutesForTask(unscheduledTask, cat))
    }
}
