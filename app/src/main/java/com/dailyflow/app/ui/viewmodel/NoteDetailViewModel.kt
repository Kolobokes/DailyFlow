package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.data.repository.NoteRepository
import com.dailyflow.app.data.repository.TaskRepository
import com.dailyflow.app.export.TextExportManager
import com.dailyflow.app.ui.components.CategoryDraft
import com.dailyflow.app.util.FileStorageManager
import com.dailyflow.app.util.NoteActionsHelper
import com.dailyflow.app.util.QuickAddDraftHolder
import com.dailyflow.app.util.QuickAddNoteDraft
import com.dailyflow.app.util.TagParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

data class NoteDetailUiState(
    val note: Note? = null,
    val categories: List<Category> = emptyList(),
    val isNewNote: Boolean = true,
    val isLoading: Boolean = true,
    val isChecklist: Boolean = false,
    val checklistItems: List<ChecklistItem> = emptyList(),
    val suggestedTags: List<String> = emptyList(),
    val initialDraft: QuickAddNoteDraft? = null
)

@HiltViewModel
class NoteDetailViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    private val exportManager: TextExportManager,
    private val fileStorageManager: FileStorageManager,
    private val quickAddDraftHolder: QuickAddDraftHolder,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val noteId: String? = savedStateHandle.get("noteId")
    private val categoryId: String? = savedStateHandle.get("categoryId")

    private val _uiState = MutableStateFlow(NoteDetailUiState())
    val uiState: StateFlow<NoteDetailUiState> = _uiState.asStateFlow()
    
    val initialCategoryId: String? = categoryId

    init {
        viewModelScope.launch {
            val categories = categoryRepository.getNoteCategories().first()
            val allNotes = noteRepository.getAllNotes().first()
            val suggestedTags = TagParser.collectSuggestions(allNotes.map { it.tags })
            if (noteId != null) {
                val note = noteRepository.getNoteById(noteId)
                _uiState.value = NoteDetailUiState(
                    note = note,
                    categories = categories,
                    isNewNote = false,
                    isLoading = false,
                    isChecklist = note?.isChecklist ?: false,
                    checklistItems = note?.checklistItems ?: emptyList(),
                    suggestedTags = suggestedTags
                )
            } else {
                val draft = quickAddDraftHolder.consumeNoteDraft()
                val draftChecklistItems = if (draft?.isChecklist == true && draft.content.isNotBlank()) {
                    draft.content.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .map { ChecklistItem(UUID.randomUUID().toString(), it, false) }
                } else {
                    emptyList()
                }
                _uiState.value = NoteDetailUiState(
                    categories = categories,
                    isNewNote = true,
                    isLoading = false,
                    isChecklist = draft?.isChecklist ?: false,
                    checklistItems = draftChecklistItems,
                    suggestedTags = suggestedTags,
                    initialDraft = draft
                )
            }
        }
    }

    suspend fun copyFileToStorage(sourceUri: android.net.Uri, noteId: String): String? {
        return fileStorageManager.copyFileToStorage(sourceUri, noteId)
    }

    fun saveNote(
        title: String,
        content: String,
        categoryId: String?,
        dateTime: LocalDateTime?,
        isCompleted: Boolean,
        isChecklist: Boolean,
        checklistItems: List<ChecklistItem>,
        attachedFileName: String? = null,
        noteIdForNewNote: String? = null,
        tags: List<String> = emptyList(),
        isPinned: Boolean = false
    ) {
        viewModelScope.launch {
            val finalNoteId = noteId ?: noteIdForNewNote ?: UUID.randomUUID().toString()
            val now = LocalDateTime.now()
            
            // Если есть старый файл и он отличается от нового, удаляем старый
            val oldNote = _uiState.value.note
            if (oldNote != null && oldNote.attachedFileUri != null && oldNote.attachedFileUri != attachedFileName) {
                fileStorageManager.deleteFile(oldNote.attachedFileUri!!)
            }
            
            val noteToSave = if (noteId == null) {
                Note(
                    id = finalNoteId,
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    dateTime = dateTime,
                    isCompleted = isCompleted,
                    isChecklist = isChecklist,
                    checklistItems = checklistItems,
                    attachedFileUri = attachedFileName,
                    tags = TagParser.mergeTags(tags),
                    isPinned = isPinned,
                    createdAt = now,
                    updatedAt = now
                )
            } else {
                _uiState.value.note!!.copy(
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    dateTime = dateTime,
                    isCompleted = isCompleted,
                    isChecklist = isChecklist,
                    checklistItems = checklistItems,
                    attachedFileUri = attachedFileName,
                    tags = TagParser.mergeTags(tags),
                    isPinned = isPinned,
                    updatedAt = now
                )
            }
            if (noteId == null) {
                noteRepository.insertNote(noteToSave)
            } else {
                noteRepository.updateNote(noteToSave)
            }
        }
    }

    fun deleteNote() {
        viewModelScope.launch {
            if (noteId != null) {
                val note = _uiState.value.note!!
                // Удаляем прикрепленный файл, если он есть
                note.attachedFileUri?.let { fileName ->
                    fileStorageManager.deleteFile(fileName)
                }
                noteRepository.deleteNote(note)
            }
        }
    }
    
    fun getFileUri(fileName: String): android.net.Uri? {
        return fileStorageManager.getFileUri(fileName)
    }
    
    fun getFile(fileName: String): java.io.File? {
        return fileStorageManager.getFile(fileName)
    }

    suspend fun exportCurrentNote(): String? {
        val id = noteId ?: return null
        return exportManager.exportNote(id)
    }

    fun convertNoteToTask(
        title: String,
        content: String,
        isChecklist: Boolean,
        checklistItems: List<ChecklistItem>,
        category: Category?,
        tags: List<String>,
        noteDateTime: LocalDateTime?,
        fallbackTitle: String,
        onTaskCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val task = NoteActionsHelper.buildTaskFromNote(
                title = title,
                content = content,
                isChecklist = isChecklist,
                checklistItems = checklistItems,
                categoryId = category?.takeIf { it.forTasks }?.id,
                tags = tags,
                noteDateTime = noteDateTime,
                defaultDurationMinutes = category?.defaultDurationMinutes,
                fallbackTitle = fallbackTitle
            )
            taskRepository.insertTask(task)
            onTaskCreated(task.id)
        }
    }

    fun createQuickCategory(
        draft: CategoryDraft,
        onCreated: (Category) -> Unit
    ) {
        viewModelScope.launch {
            val created = categoryRepository.createQuickCategory(
                name = draft.name,
                color = draft.color,
                icon = draft.icon,
                forTasks = draft.forTasks,
                forNotes = draft.forNotes,
                defaultCalendarId = draft.defaultCalendarId,
                defaultDurationMinutes = draft.defaultDurationMinutes,
                keywords = draft.keywords
            )
            val refreshed = categoryRepository.getNoteCategories().first()
            _uiState.value = _uiState.value.copy(categories = refreshed)
            onCreated(created)
        }
    }
}