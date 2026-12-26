package com.dailyflow.app.ui.theme

import com.dailyflow.app.data.DefaultCategories
import com.dailyflow.app.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryVisualsTest {

    @Test
    fun emojiEncodeExtract_roundTripsCleanly() {
        val encoded = CategoryVisualMath.encodeEmoji("🎯")
        assertEquals("emoji:🎯", encoded)
        assertTrue(CategoryVisualMath.isEmojiKey(encoded))
        assertEquals("🎯", CategoryVisualMath.extractEmoji(encoded))

        // Idempotent encoding
        assertEquals("emoji:🎯", CategoryVisualMath.encodeEmoji(encoded))

        // Non-emoji icon keys
        assertFalse(CategoryVisualMath.isEmojiKey("work"))
        assertNull(CategoryVisualMath.extractEmoji("work"))
    }

    @Test
    fun adaptiveContrast_darkensLightColorsOnLightTheme_andLightensDarkColorsOnDarkTheme() {
        val whiteArgb = CategoryVisualMath.parseHexToArgb("#FFFFFF")
        val adjustedOnLight = CategoryVisualMath.adjustForReadableForeground(whiteArgb, isDarkTheme = false)
        assertTrue(
            "Expected light color to be darkened on light theme",
            CategoryVisualMath.relativeLuminance(adjustedOnLight) < 0.55
        )

        val blackArgb = CategoryVisualMath.parseHexToArgb("#000000")
        val adjustedOnDark = CategoryVisualMath.adjustForReadableForeground(blackArgb, isDarkTheme = true)
        assertTrue(
            "Expected dark color to be lightened on dark theme",
            CategoryVisualMath.relativeLuminance(adjustedOnDark) > 0.45
        )

        val indigoArgb = CategoryVisualMath.parseHexToArgb("#4F6AF5")
        assertEquals(
            indigoArgb,
            CategoryVisualMath.adjustForReadableForeground(indigoArgb, isDarkTheme = false)
        )
    }

    @Test
    fun iconRegistry_resolvesAllLegacyKeysAndSupportsSearch() {
        val legacySampleKeys = listOf(
            "work", "home", "health", "education", "finance", "shopping", "sport",
            "star", "favorite", "fitness_center", "savings", "rocket_launch",
            "local_cafe", "flight", "palette", "shield", "bug_report"
        )
        for (key in legacySampleKeys) {
            assertTrue("Missing icon key: $key", CategoryIconRegistry.hasVectorKey(key))
        }
        assertTrue(CategoryIconRegistry.allIcons.size >= 90)

        val ruResults = CategoryIconRegistry.searchIcons("спорт")
        assertTrue(ruResults.any { it.key == "fitness_center" || it.key == "sport" })

        val enResults = CategoryIconRegistry.searchIcons("flight")
        assertTrue(enResults.any { it.key == "flight" })
    }

    @Test
    fun starterPack_localizedAndSkipsDuplicatesByIdOrName() {
        val ruPack = DefaultCategories.buildStarterPack(isRussian = true)
        val enPack = DefaultCategories.buildStarterPack(isRussian = false)
        assertEquals(6, ruPack.size)
        assertEquals(6, enPack.size)
        assertNotEquals(ruPack.first().name, enPack.first().name)

        val existing = listOf(
            Category(id = "custom_1", name = "работа", color = "#4F6AF5", icon = "work"),
            Category(id = "starter_health", name = "Спорт", color = "#10B981", icon = "sport")
        )
        val missing = DefaultCategories.filterMissingStarterCategories(existing, isRussian = true)
        assertEquals(4, missing.size)
        assertTrue(missing.none { it.id == "starter_work" })
        assertTrue(missing.none { it.id == "starter_health" })
    }
}
