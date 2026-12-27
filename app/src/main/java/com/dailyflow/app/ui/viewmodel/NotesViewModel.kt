package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.NoteRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.util.FilterStateHelper
import com.dailyflow.app.util.NoteActionsHelper
import com.dailyflow.app.util.NoteTypeFilter
import com.dailyflow.app.util.TagParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private data class NoteFilterCriteria(
        val categoryId: String?,
        val tag: String?,
        val noteType: NoteTypeFilter,
        val showCompleted: Boolean,
        val pinnedOnly: Boolean
    )

    private val selectedDate: String? = savedStateHandle.get<String?>("date")

    val hasDateFilter: Boolean = !selectedDate.isNullOrBlank()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _showCompleted = MutableStateFlow(false)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()

    private val _noteTypeFilter = MutableStateFlow(NoteTypeFilter.ALL)
    val noteTypeFilter: StateFlow<NoteTypeFilter> = _noteTypeFilter.asStateFlow()

    private val _pinnedOnly = MutableStateFlow(false)
    val pinnedOnly: StateFlow<Boolean> = _pinnedOnly.asStateFlow()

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

    private val filterCriteria = combine(
        selectedCategoryId,
        selectedTag,
        noteTypeFilter,
        showCompleted,
        pinnedOnly
    ) { catId, tag, type, showComp, pinned ->
        NoteFilterCriteria(catId, tag, type, showComp, pinned)
    }

    val filteredNotes: StateFlow<List<Note>> = combine(
        allNotes,
        filterCriteria,
        searchQuery
    ) { notes, criteria, query ->
        notes.filter { note ->
            val matchesCompleted = criteria.showCompleted || !note.isCompleted
            val matchesPinned = !criteria.pinnedOnly || note.isPinned
            val matchesType = FilterStateHelper.matchesNoteType(note, criteria.noteType)
            val matchesCategory = criteria.categoryId == null || note.categoryId == criteria.categoryId
            val matchesTag = criteria.tag.isNullOrBlank() || note.tags.any { it.equals(criteria.tag, ignoreCase = true) }
            val matchesQuery = NoteActionsHelper.matchesSearch(note, query)
            matchesCompleted && matchesPinned && matchesType && matchesCategory && matchesTag && matchesQuery
        }.sortedByDescending { it.isPinned }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun clearCategory() {
        _selectedCategoryId.value = null
    }

    fun toggleTag(tag: String) {
        _selectedTag.value = if (_selectedTag.value.equals(tag, ignoreCase = true)) null else tag
    }

    fun clearTag() {
        _selectedTag.value = null
    }

    fun setNoteTypeFilter(type: NoteTypeFilter) {
        _noteTypeFilter.value = type
    }

    fun toggleChecklistsQuickFilter() {
        _noteTypeFilter.value = if (_noteTypeFilter.value == NoteTypeFilter.CHECKLISTS) {
            NoteTypeFilter.ALL
        } else {
            NoteTypeFilter.CHECKLISTS
        }
    }

    fun togglePinnedOnly() {
        _pinnedOnly.value = !_pinnedOnly.value
    }

    fun setPinnedOnly(value: Boolean) {
        _pinnedOnly.value = value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleShowCompleted(show: Boolean) {
        _showCompleted.value = show
    }

    fun resetAllFilters() {
        _selectedCategoryId.value = null
        _selectedTag.value = null
        _noteTypeFilter.value = NoteTypeFilter.ALL
        _showCompleted.value = false
        _pinnedOnly.value = false
    }

    fun toggleNotePinned(note: Note) {
        viewModelScope.launch {
            noteRepository.updateNotePinned(note.id, !note.isPinned)
        }
    }

    fun toggleNoteCompleted(note: Note) {
        viewModelScope.launch {
            noteRepository.updateNoteCompletion(note.id, !note.isCompleted)
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            noteRepository.deleteNote(note)
        }
    }

    fun convertNoteToTask(
        note: Note,
        category: Category?,
        fallbackTitle: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val task = NoteActionsHelper.buildTaskFromNote(
                title = note.title,
                content = note.content,
                isChecklist = note.isChecklist,
                checklistItems = note.checklistItems.orEmpty(),
                categoryId = category?.takeIf { it.forTasks }?.id,
                tags = note.tags,
                noteDateTime = note.dateTime,
                defaultDurationMinutes = category?.defaultDurationMinutes,
                fallbackTitle = fallbackTitle
            )
            taskRepository.insertTask(task)
            onCreated(task.id)
        }
    }
}
