package com.dailyflow.app.ui.viewmodel

import com.dailyflow.app.data.database.Converters
import com.dailyflow.app.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryOrderAndConvertersTest {

    private val catA = Category(id = "a", name = "Work", color = "#4F6AF5", icon = "work", sortOrder = 0)
    private val catB = Category(id = "b", name = "Home", color = "#8B5CF6", icon = "home", sortOrder = 1)
    private val catC = Category(id = "c", name = "Health", color = "#10B981", icon = "health", sortOrder = 2)

    @Test
    fun moveCategory_reordersAndReindexesSortOrder() {
        val movedUp = CategoryOrderHelper.moveCategory(listOf(catA, catB, catC), "c", moveUp = true)!!
        assertEquals(listOf("a", "c", "b"), movedUp.map { it.id })
        assertEquals(listOf(0, 1, 2), movedUp.map { it.sortOrder })

        val movedDown = CategoryOrderHelper.moveCategory(listOf(catA, catB, catC), "a", moveUp = false)!!
        assertEquals(listOf("b", "a", "c"), movedDown.map { it.id })
        assertEquals(listOf(0, 1, 2), movedDown.map { it.sortOrder })
    }

    @Test
    fun moveCategory_returnsNullAtBoundariesOrMissingId() {
        assertNull(CategoryOrderHelper.moveCategory(listOf(catA, catB), "a", moveUp = true))
        assertNull(CategoryOrderHelper.moveCategory(listOf(catA, catB), "b", moveUp = false))
        assertNull(CategoryOrderHelper.moveCategory(listOf(catA, catB), "missing", moveUp = true))
    }

    @Test
    fun converters_tagsRoundTripAndCleanDuplicates() {
        val converters = Converters()
        assertEquals("", converters.fromTags(emptyList()))
        assertEquals(emptyList<String>(), converters.toTags(""))
        assertEquals(emptyList<String>(), converters.toTags(null))

        val raw = converters.fromTags(listOf("#звонок", "Срочно", "звонок", "  проект-А  ", ""))
        val parsed = converters.toTags(raw)
        assertEquals(listOf("звонок", "Срочно", "проект-А"), parsed)

        // Legacy/CSV fallback parsing
        assertEquals(listOf("work", "office"), converters.toTags("#work, office, WORK"))
    }
}
