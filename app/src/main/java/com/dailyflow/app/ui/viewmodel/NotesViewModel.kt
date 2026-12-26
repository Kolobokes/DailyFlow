package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.NoteRepository
import com.dailyflow.app.util.TagParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val categoryRepository: CategoryRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val selectedDate: String? = savedStateHandle.get<String?>("date")

    val hasDateFilter: Boolean = !selectedDate.isNullOrBlank()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _showCompleted = MutableStateFlow(false)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()

    private val allNotes: StateFlow<List<Note>> = run {
        val parsedDate = selectedDate
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it).atStartOfDay() }.getOrNull() }

        if (parsedDate != null) {
            noteRepository.getNotesForDate(parsedDate)
        } else {
            noteRepository.getAllNotes()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val categories: StateFlow<List<Category>> = categoryRepository.getNoteCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryNoteCounts: StateFlow<Map<String, Int>> = combine(
        allNotes,
        showCompleted
    ) { notes, includeCompleted ->
        val visible = if (includeCompleted) notes else notes.filter { !it.isCompleted }
        visible.mapNotNull { it.categoryId }.groupingBy { it }.eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val availableTags: StateFlow<List<String>> = combine(
        allNotes,
        showCompleted
    ) { notes, includeCompleted ->
        val visible = if (includeCompleted) notes else notes.filter { !it.isCompleted }
        TagParser.collectSuggestions(visible.map { it.tags }, limit = 20)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredNotes: StateFlow<List<Note>> = combine(
        allNotes,
        selectedCategoryId,
        selectedTag,
        showCompleted
    ) { notes, categoryId, tag, showCompleted ->
        notes.filter { note ->
            val matchesCompleted = showCompleted || !note.isCompleted
            val matchesCategory = categoryId == null || note.categoryId == categoryId
            val matchesTag = tag.isNullOrBlank() || note.tags.any { it.equals(tag, ignoreCase = true) }
            matchesCompleted && matchesCategory && matchesTag
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun toggleTag(tag: String) {
        _selectedTag.value = if (_selectedTag.value.equals(tag, ignoreCase = true)) null else tag
    }

    fun toggleShowCompleted(show: Boolean) {
        _showCompleted.value = show
    }
}
