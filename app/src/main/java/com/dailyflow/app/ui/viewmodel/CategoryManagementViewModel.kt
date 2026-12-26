package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.components.CategoryDraft
import com.dailyflow.app.ui.screen.CategoryFilterType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryItemUi(
    val category: Category,
    val taskCount: Int = 0,
    val noteCount: Int = 0
)

/**
 * Pure helper for reordering categories (100% unit-testable).
 */
object CategoryOrderHelper {
    fun moveCategory(
        categories: List<Category>,
        categoryId: String,
        moveUp: Boolean
    ): List<Category>? {
        val currentIndex = categories.indexOfFirst { it.id == categoryId }
        if (currentIndex == -1) return null
        val targetIndex = if (moveUp) currentIndex - 1 else currentIndex + 1
        if (targetIndex !in categories.indices) return null

        val mutable = categories.toMutableList()
        val moved = mutable.removeAt(currentIndex)
        mutable.add(targetIndex, moved)
        return mutable.mapIndexed { idx, cat -> cat.copy(sortOrder = idx) }
    }
}

@HiltViewModel
class CategoryManagementViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val deviceCalendarRepository: DeviceCalendarRepository,
    private val settingsManager: SettingsManager
) : ViewModel() {

    val writableCalendars: StateFlow<List<DeviceCalendar>> = settingsManager.calendarSyncSettings
        .map { settings ->
            if (settings.isEnabled && deviceCalendarRepository.hasWritePermission()) {
                deviceCalendarRepository.getDeviceCalendars().filter { it.isWritable }
            } else {
                emptyList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _showArchived = MutableStateFlow(false)
    val showArchived: StateFlow<Boolean> = _showArchived.asStateFlow()

    private val _filterType = MutableStateFlow(CategoryFilterType.ALL)
    val filterType: StateFlow<CategoryFilterType> = _filterType.asStateFlow()

    val allCategories: StateFlow<List<Category>> = categoryRepository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val taskCounts: StateFlow<Map<String, Int>> = categoryRepository.observeActiveTaskCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val noteCounts: StateFlow<Map<String, Int>> = categoryRepository.observeNoteCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val categoryItems: StateFlow<List<CategoryItemUi>> = combine(
        allCategories,
        taskCounts,
        noteCounts,
        _showArchived,
        _filterType
    ) { categories, tCounts, nCounts, showArchived, filterType ->
        val filteredByArchive = if (showArchived) {
            categories
        } else {
            categories.filter { !it.isArchived }
        }

        val filteredByScope = when (filterType) {
            CategoryFilterType.ALL -> filteredByArchive
            CategoryFilterType.FOR_TASKS -> filteredByArchive.filter { it.forTasks }
            CategoryFilterType.FOR_NOTES -> filteredByArchive.filter { it.forNotes }
        }

        filteredByScope.map { cat ->
            CategoryItemUi(
                category = cat,
                taskCount = tCounts[cat.id] ?: 0,
                noteCount = nCounts[cat.id] ?: 0
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleShowArchived(show: Boolean) {
        _showArchived.value = show
    }

    fun setFilterType(type: CategoryFilterType) {
        _filterType.value = type
    }

    fun saveCategory(draft: CategoryDraft) {
        val trimmed = draft.name.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            if (draft.id == null) {
                categoryRepository.createQuickCategory(
                    name = trimmed,
                    color = draft.color,
                    icon = draft.icon,
                    forTasks = draft.forTasks,
                    forNotes = draft.forNotes,
                    defaultCalendarId = draft.defaultCalendarId,
                    defaultDurationMinutes = draft.defaultDurationMinutes,
                    keywords = draft.keywords
                )
            } else {
                val existing = allCategories.value.find { it.id == draft.id }
                val updated = existing?.copy(
                    name = trimmed,
                    color = draft.color,
                    icon = draft.icon,
                    forTasks = draft.forTasks,
                    forNotes = draft.forNotes,
                    defaultCalendarId = draft.defaultCalendarId,
                    defaultDurationMinutes = draft.defaultDurationMinutes,
                    keywords = draft.keywords
                ) ?: Category(
                    id = draft.id,
                    name = trimmed,
                    color = draft.color,
                    icon = draft.icon,
                    forTasks = draft.forTasks,
                    forNotes = draft.forNotes,
                    defaultCalendarId = draft.defaultCalendarId,
                    defaultDurationMinutes = draft.defaultDurationMinutes,
                    keywords = draft.keywords
                )
                categoryRepository.updateCategory(updated)
            }
        }
    }

    fun moveCategory(categoryId: String, moveUp: Boolean) {
        val visible = categoryItems.value.map { it.category }
        val reorderedVisible = CategoryOrderHelper.moveCategory(visible, categoryId, moveUp) ?: return

        viewModelScope.launch {
            // Merge visible reordered items back into the full list preserving hidden items' relative order
            val visibleIds = reorderedVisible.map { it.id }.toSet()
            val remaining = allCategories.value.filter { it.id !in visibleIds }
            categoryRepository.persistSortOrder(reorderedVisible + remaining)
        }
    }

    fun archiveCategory(id: String) {
        viewModelScope.launch {
            categoryRepository.archiveCategory(id)
        }
    }

    fun unarchiveCategory(id: String) {
        viewModelScope.launch {
            categoryRepository.unarchiveCategory(id)
        }
    }

    fun deleteCategory(categoryId: String, targetCategoryId: String?) {
        viewModelScope.launch {
            categoryRepository.deleteCategoryWithReassignment(categoryId, targetCategoryId)
        }
    }

    fun addStarterCategories(isRussian: Boolean, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val added = categoryRepository.addMissingStarterCategories(isRussian)
            onDone(added)
        }
    }
}
