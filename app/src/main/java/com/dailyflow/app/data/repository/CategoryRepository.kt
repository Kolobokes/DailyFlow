package com.dailyflow.app.data.repository

import com.dailyflow.app.data.DefaultCategories
import com.dailyflow.app.data.dao.CategoryDao
import com.dailyflow.app.data.dao.NoteDao
import com.dailyflow.app.data.dao.TaskDao
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.security.SettingsManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val taskDao: TaskDao,
    private val noteDao: NoteDao,
    private val settingsManager: SettingsManager
) {

    fun getAllCategories(): Flow<List<Category>> = categoryDao.getAllCategories()

    fun getTaskCategories(): Flow<List<Category>> = categoryDao.getTaskCategories()

    fun getNoteCategories(): Flow<List<Category>> = categoryDao.getNoteCategories()

    fun observeActiveTaskCounts(): Flow<Map<String, Int>> =
        categoryDao.observeActiveTaskCountsByCategory().map { rows ->
            rows.associate { it.categoryId to it.count }
        }

    fun observeNoteCounts(): Flow<Map<String, Int>> =
        categoryDao.observeNoteCountsByCategory().map { rows ->
            rows.associate { it.categoryId to it.count }
        }

    suspend fun insertCategory(category: Category) = categoryDao.insertCategory(category)

    suspend fun updateCategory(category: Category) = categoryDao.updateCategory(category)

    suspend fun createQuickCategory(
        name: String,
        color: String,
        icon: String,
        forTasks: Boolean = true,
        forNotes: Boolean = true,
        defaultCalendarId: Long? = null,
        defaultDurationMinutes: Int? = null,
        keywords: String? = null
    ): Category {
        val nextSortOrder = (categoryDao.getMaxSortOrder() ?: -1) + 1
        val created = Category(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            color = color,
            icon = icon,
            forTasks = forTasks,
            forNotes = forNotes,
            sortOrder = nextSortOrder,
            defaultCalendarId = defaultCalendarId,
            defaultDurationMinutes = defaultDurationMinutes,
            keywords = keywords?.trim()?.takeIf { it.isNotEmpty() }
        )
        categoryDao.insertCategory(created)
        return created
    }

    suspend fun archiveCategory(id: String) = categoryDao.archiveCategory(id)

    suspend fun unarchiveCategory(id: String) = categoryDao.unarchiveCategory(id)

    suspend fun deleteCategoryById(id: String) = categoryDao.deleteCategoryById(id)

    /**
     * Reassigns all tasks and notes belonging to [categoryId] to [targetCategoryId] (or null),
     * then permanently removes the category.
     */
    suspend fun deleteCategoryWithReassignment(
        categoryId: String,
        targetCategoryId: String?
    ) {
        val safeTarget = targetCategoryId?.takeIf { it != categoryId }
        taskDao.reassignCategory(categoryId, safeTarget)
        noteDao.reassignCategory(categoryId, safeTarget)
        categoryDao.deleteCategoryById(categoryId)
    }

    /**
     * Persists a new ordering for the provided categories (assigning consecutive sortOrder indices).
     */
    suspend fun persistSortOrder(orderedCategories: List<Category>) {
        val reindexed = orderedCategories.mapIndexed { index, category ->
            category.copy(sortOrder = index)
        }
        if (reindexed.isNotEmpty()) {
            categoryDao.updateCategories(reindexed)
        }
    }

    /**
     * Populates a curated starter pack once on a completely fresh install.
     */
    suspend fun ensureStarterCategoriesOnFirstRun(isRussian: Boolean): Int {
        if (settingsManager.isDefaultCategoriesSeeded()) return 0
        val existing = categoryDao.getAllCategoriesSnapshot()
        if (existing.isNotEmpty()) {
            settingsManager.markDefaultCategoriesSeeded()
            return 0
        }
        val starter = DefaultCategories.buildStarterPack(isRussian)
        categoryDao.insertCategoriesIfAbsent(starter)
        settingsManager.markDefaultCategoriesSeeded()
        return starter.size
    }

    /**
     * Adds any missing starter categories on explicit user request (skips duplicates by id or name).
     */
    suspend fun addMissingStarterCategories(isRussian: Boolean): Int {
        val existing = categoryDao.getAllCategoriesSnapshot()
        val missing = DefaultCategories.filterMissingStarterCategories(existing, isRussian)
        if (missing.isNotEmpty()) {
            val baseOrder = (categoryDao.getMaxSortOrder() ?: -1) + 1
            val ordered = missing.mapIndexed { idx, cat -> cat.copy(sortOrder = baseOrder + idx) }
            categoryDao.insertCategoriesIfAbsent(ordered)
        }
        settingsManager.markDefaultCategoriesSeeded()
        return missing.size
    }
}
