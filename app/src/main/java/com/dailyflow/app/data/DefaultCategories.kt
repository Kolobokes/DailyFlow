package com.dailyflow.app.data

import com.dailyflow.app.data.model.Category

/**
 * Curated starter life-sphere categories for first launch or one-tap "Add starter pack".
 */
object DefaultCategories {

    fun buildStarterPack(isRussian: Boolean): List<Category> {
        return listOf(
            Category(
                id = "starter_work",
                name = if (isRussian) "Работа" else "Work",
                color = "#4F6AF5",
                icon = "work",
                forTasks = true,
                forNotes = true,
                sortOrder = 0
            ),
            Category(
                id = "starter_personal",
                name = if (isRussian) "Личное" else "Personal",
                color = "#8B5CF6",
                icon = "home",
                forTasks = true,
                forNotes = true,
                sortOrder = 1
            ),
            Category(
                id = "starter_health",
                name = if (isRussian) "Здоровье" else "Health",
                color = "#10B981",
                icon = "fitness_center",
                forTasks = true,
                forNotes = true,
                sortOrder = 2
            ),
            Category(
                id = "starter_shopping",
                name = if (isRussian) "Покупки" else "Shopping",
                color = "#F59E0B",
                icon = "shopping",
                forTasks = true,
                forNotes = true,
                sortOrder = 3
            ),
            Category(
                id = "starter_finance",
                name = if (isRussian) "Финансы" else "Finance",
                color = "#0EA5E9",
                icon = "savings",
                forTasks = true,
                forNotes = true,
                sortOrder = 4
            ),
            Category(
                id = "starter_learning",
                name = if (isRussian) "Учёба" else "Learning",
                color = "#EC4899",
                icon = "education",
                forTasks = true,
                forNotes = true,
                sortOrder = 5
            )
        )
    }

    /**
     * Returns only starter categories not already present by id or case-insensitive name.
     */
    fun filterMissingStarterCategories(
        existing: List<Category>,
        isRussian: Boolean
    ): List<Category> {
        val existingIds = existing.map { it.id }.toSet()
        val existingNames = existing.map { it.name.trim().lowercase() }.toSet()
        return buildStarterPack(isRussian).filter { candidate ->
            candidate.id !in existingIds && candidate.name.trim().lowercase() !in existingNames
        }
    }
}
