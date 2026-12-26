package com.dailyflow.app.data.repository

import com.dailyflow.app.data.DefaultCategories
import com.dailyflow.app.data.dao.CategoryDao
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.security.SettingsManager
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val settingsManager: SettingsManager
) {
    
    fun getAllCategories(): Flow<List<Category>> = categoryDao.getAllCategories()

    fun getTaskCategories(): Flow<List<Category>> = categoryDao.getTaskCategories()

    fun getNoteCategories(): Flow<List<Category>> = categoryDao.getNoteCategories()
    
    suspend fun insertCategory(category: Category) = categoryDao.insertCategory(category)
    
    suspend fun updateCategory(category: Category) = categoryDao.updateCategory(category)
    
    suspend fun archiveCategory(id: String) = categoryDao.archiveCategory(id)

    suspend fun unarchiveCategory(id: String) = categoryDao.unarchiveCategory(id)

    suspend fun deleteCategoryById(id: String) = categoryDao.deleteCategoryById(id)

    /**
     * Populates a curated starter pack once on a completely fresh install.
     * Never overwrites or re-adds categories if the user already has categories or seeded previously.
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
            categoryDao.insertCategoriesIfAbsent(missing)
        }
        settingsManager.markDefaultCategoriesSeeded()
        return missing.size
    }
}
