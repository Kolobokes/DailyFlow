package com.dailyflow.app.data.dao

import androidx.room.*
import com.dailyflow.app.data.model.Category
import kotlinx.coroutines.flow.Flow

data class CategoryCountRow(
    val categoryId: String,
    val count: Int
)

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun getAllCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategoriesSnapshot(): List<Category>

    @Query("SELECT * FROM categories WHERE forTasks = 1 AND isArchived = 0 ORDER BY sortOrder ASC, name ASC")
    fun getTaskCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE forNotes = 1 AND isArchived = 0 ORDER BY sortOrder ASC, name ASC")
    fun getNoteCategories(): Flow<List<Category>>

    @Query("SELECT MAX(sortOrder) FROM categories")
    suspend fun getMaxSortOrder(): Int?

    @Query("SELECT categoryId AS categoryId, COUNT(*) AS count FROM tasks WHERE categoryId IS NOT NULL AND status != 'CANCELLED' GROUP BY categoryId")
    fun observeActiveTaskCountsByCategory(): Flow<List<CategoryCountRow>>

    @Query("SELECT categoryId AS categoryId, COUNT(*) AS count FROM notes WHERE categoryId IS NOT NULL GROUP BY categoryId")
    fun observeNoteCountsByCategory(): Flow<List<CategoryCountRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: Category)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIfAbsent(categories: List<Category>)

    @Update
    suspend fun updateCategory(category: Category)

    @Update
    suspend fun updateCategories(categories: List<Category>)

    @Query("UPDATE categories SET isArchived = 1 WHERE id = :id")
    suspend fun archiveCategory(id: String)

    @Query("UPDATE categories SET isArchived = 0 WHERE id = :id")
    suspend fun unarchiveCategory(id: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)
}
