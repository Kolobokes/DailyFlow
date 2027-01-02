package com.dailyflow.app.ui.screen

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.ChecklistItem
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.components.CategoryEditorBottomSheet
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.DetectedLinksBar
import com.dailyflow.app.ui.components.ModernPickerOption
import com.dailyflow.app.ui.components.ModernPickerSheet
import com.dailyflow.app.ui.components.ModernPopupMenu
import com.dailyflow.app.ui.components.ModernPopupMenuItem
import com.dailyflow.app.ui.components.TagEditorSection
import com.dailyflow.app.ui.components.VoiceInputButton
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CompletedColor
import com.dailyflow.app.ui.viewmodel.NoteDetailViewModel
import com.dailyflow.app.util.FormattedTextEdit
import com.dailyflow.app.util.NoteActionsHelper
import com.dailyflow.app.util.NoteFormattingHelper
import com.dailyflow.app.util.NoteTemplate
import com.dailyflow.app.util.SubtasksHelper
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(
    navController: NavController,
    viewModel: NoteDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isDark = isAppInDarkTheme()

    val currentLocale = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }
    val isRussian = remember(currentLocale) { currentLocale.language.equals("ru", ignoreCase = true) }

    val localizedContext = remember(context, currentLocale) {
        val config = Configuration(context.resources.configuration)
        config.setLocale(currentLocale)
        context.createConfigurationContext(config)
    }
    val localizedConfiguration = remember(localizedContext) { localizedContext.resources.configuration }

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(TextFieldValue("")) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var dateTime by remember { mutableStateOf<LocalDateTime?>(null) }
    var isCompleted by remember { mutableStateOf(false) }
    var isPinned by remember { mutableStateOf(false) }
    var isChecklist by remember { mutableStateOf(false) }
    val checklistItems = remember { mutableStateListOf<ChecklistItem>() }
    var newChecklistItemText by remember { mutableStateOf("") }
    var attachedFileName by remember { mutableStateOf<String?>(null) }
    var attachedFileDisplayName by remember { mutableStateOf<String?>(null) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }

    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var showCreateCategorySheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showUnsavedChangesDialog by remember { mutableStateOf(false) }
    val templates = remember(isRussian) { NoteFormattingHelper.buildTemplates(isRussian) }

    val datePickerState = rememberDatePickerState()
    val currentNoteId = remember(uiState.note?.id) { uiState.note?.id ?: UUID.randomUUID().toString() }

    // Initial values for dirty-state tracking
    var initialTitle by remember { mutableStateOf("") }
    var initialContent by remember { mutableStateOf("") }
    var initialCategory by remember { mutableStateOf<Category?>(null) }
    var initialDateTime by remember { mutableStateOf<LocalDateTime?>(null) }
    var initialIsCompleted by remember { mutableStateOf(false) }
    var initialIsPinned by remember { mutableStateOf(false) }
    var initialIsChecklist by remember { mutableStateOf(false) }
    val initialChecklistItems = remember { mutableStateListOf<ChecklistItem>() }
    var initialAttachedFileUri by remember { mutableStateOf<String?>(null) }
    var initialTags by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(uiState.categories, viewModel.initialCategoryId) {
        if (selectedCategory == null && viewModel.initialCategoryId != null && uiState.categories.isNotEmpty()) {
            selectedCategory = uiState.categories.find { it.id == viewModel.initialCategoryId }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            coroutineScope.launch {
                val fileName = viewModel.copyFileToStorage(it, currentNoteId)
                if (fileName != null) {
                    attachedFileName = fileName
                    try {
                        context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIndex >= 0 && cursor.moveToFirst()) {
                                attachedFileDisplayName = cursor.getString(nameIndex) ?: context.getString(R.string.file_default_name)
                            } else {
                                attachedFileDisplayName = context.getString(R.string.file_default_name)
                            }
                        } ?: run {
                            attachedFileDisplayName = it.path?.substringAfterLast('/') ?: context.getString(R.string.file_default_name)
                        }
                    } catch (e: Exception) {
                        attachedFileDisplayName = context.getString(R.string.file_default_name)
                    }
                    Toast.makeText(context, context.getString(R.string.note_file_attached), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.note_file_attach_error), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var pendingNoteExport by remember { mutableStateOf<String?>(null) }
    val exportNoteTimestampFormatter = remember { DateTimeFormatter.ofPattern("yyyyMMdd_HHmm") }
    val noteExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingNoteExport
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(text.toByteArray(StandardCharsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.note_exported_toast), Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.file_save_error), Toast.LENGTH_SHORT).show()
            }
        }
        pendingNoteExport = null
    }

    LaunchedEffect(uiState.note, uiState.isLoading) {
        if (uiState.isLoading) return@LaunchedEffect
        val note = uiState.note
        if (note != null) {
            title = note.title
            content = TextFieldValue(note.content)
            selectedCategory = uiState.categories.find { it.id == note.categoryId }
            dateTime = note.dateTime
            isCompleted = note.isCompleted
            isPinned = note.isPinned
            attachedFileName = note.attachedFileUri
            if (note.attachedFileUri != null) {
                val file = viewModel.getFile(note.attachedFileUri)
                attachedFileDisplayName = file?.name?.let { fileName ->
                    val noteIdPrefix = "${note.id}_"
                    if (fileName.startsWith(noteIdPrefix)) fileName.removePrefix(noteIdPrefix) else fileName
                } ?: context.getString(R.string.file_default_name)
            } else {
                attachedFileDisplayName = null
            }

            initialTitle = note.title
            initialContent = note.content
            initialCategory = uiState.categories.find { it.id == note.categoryId }
            initialDateTime = note.dateTime
            initialIsCompleted = note.isCompleted
            initialIsPinned = note.isPinned
            initialAttachedFileUri = note.attachedFileUri
            selectedTags = note.tags
            initialTags = note.tags
        } else {
            val draft = uiState.initialDraft
            if (draft != null) {
                title = draft.title
                content = if (draft.isChecklist) TextFieldValue("") else TextFieldValue(draft.content, TextRange(draft.content.length))
                selectedCategory = draft.categoryId?.let { id -> uiState.categories.find { it.id == id } }
                    ?: viewModel.initialCategoryId?.let { id -> uiState.categories.find { it.id == id } }
                dateTime = draft.dateTime
                selectedTags = draft.tags
            } else {
                selectedTags = emptyList()
            }
            initialTitle = ""
            initialContent = ""
            initialCategory = null
            initialDateTime = null
            initialIsCompleted = false
            initialIsPinned = false
            initialAttachedFileUri = null
            initialTags = emptyList()
        }
        isChecklist = uiState.isChecklist
        initialIsChecklist = uiState.isChecklist
        checklistItems.clear()
        initialChecklistItems.clear()
        val initialItems = when {
            uiState.checklistItems.isNotEmpty() -> uiState.checklistItems
            isChecklist && note != null -> parseLegacyChecklist(note.content)
            else -> emptyList()
        }
        checklistItems.addAll(initialItems)
        initialChecklistItems.addAll(initialItems)
    }

    fun currentChecklistWithDraft(): List<ChecklistItem> {
        val draft = newChecklistItemText.trim()
        return if (draft.isNotEmpty()) {
            checklistItems.toList() + ChecklistItem(UUID.randomUUID().toString(), draft, false)
        } else {
            checklistItems.toList()
        }
    }

    fun hasUnsavedChanges(): Boolean {
        val currentItems = currentChecklistWithDraft()
        val currentContentString = if (isChecklist) {
            sanitizedChecklist(currentItems).joinToString("\n") { "${it.isChecked},${it.text}" }
        } else {
            content.text
        }
        val savedInitialContent = if (initialIsChecklist) {
            sanitizedChecklist(initialChecklistItems).joinToString("\n") { "${it.isChecked},${it.text}" }
        } else {
            initialContent
        }

        return title != initialTitle ||
            currentContentString != savedInitialContent ||
            selectedCategory?.id != initialCategory?.id ||
            dateTime != initialDateTime ||
            isCompleted != initialIsCompleted ||
            isPinned != initialIsPinned ||
            isChecklist != initialIsChecklist ||
            attachedFileName != initialAttachedFileUri ||
            selectedTags != initialTags ||
            currentItems.size != initialChecklistItems.size ||
            currentItems.zip(initialChecklistItems).any { (current, initial) ->
                current.text != initial.text || current.isChecked != initial.isChecked
            }
    }

    fun handleBackNavigation() {
        if (hasUnsavedChanges()) {
            showUnsavedChangesDialog = true
        } else {
            navController.popBackStack()
        }
    }

    fun saveAndClose() {
        keyboardController?.hide()
        val finalItems = sanitizedChecklist(currentChecklistWithDraft())
        viewModel.saveNote(
            title = title.trim(),
            content = buildContent(isChecklist, content.text, finalItems),
            categoryId = selectedCategory?.id,
            dateTime = dateTime,
            isCompleted = isCompleted,
            isChecklist = isChecklist,
            checklistItems = finalItems,
            attachedFileName = attachedFileName,
            noteIdForNewNote = if (uiState.isNewNote) currentNoteId else null,
            tags = selectedTags,
            isPinned = isPinned
        )
        navController.popBackStack()
    }

    fun toggleChecklistMode() {
        val next = !isChecklist
        if (next && !isChecklist) {
            if (checklistItems.isEmpty() && content.text.isNotBlank()) {
                checklistItems.clear()
                checklistItems.addAll(
                    content.text.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .map { ChecklistItem(UUID.randomUUID().toString(), it, false) }
                )
            }
        } else if (!next && isChecklist) {
            val merged = currentChecklistWithDraft().joinToString("\n") { it.text }
            content = TextFieldValue(merged, TextRange(merged.length))
            newChecklistItemText = ""
        }
        isChecklist = next
    }

    fun applyTemplate(template: NoteTemplate) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        title = template.title
        isChecklist = template.isChecklist
        if (template.isChecklist) {
            content = TextFieldValue("")
            checklistItems.clear()
            checklistItems.addAll(
                template.checklistItems.map { it.copy(id = UUID.randomUUID().toString()) }
            )
        } else {
            checklistItems.clear()
            content = TextFieldValue(template.content, TextRange(template.content.length))
        }
        newChecklistItemText = ""
        if (template.defaultTag.isNotBlank() && selectedTags.none { it.equals(template.defaultTag, ignoreCase = true) }) {
            selectedTags = (selectedTags + template.defaultTag).take(5)
        }
    }

    fun applyFormatting(edit: FormattedTextEdit) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        content = TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd))
    }

    fun shareCurrentNote() {
        val shareText = NoteActionsHelper.buildNoteShareText(
            title = title,
            content = content.text,
            isChecklist = isChecklist,
            checklistItems = currentChecklistWithDraft(),
            tags = selectedTags,
            isRussian = isRussian
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.task_detail_share)))
        }
    }

    fun convertToTask() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val finalItems = sanitizedChecklist(currentChecklistWithDraft())
        viewModel.convertNoteToTask(
            title = title,
            content = content.text,
            isChecklist = isChecklist,
            checklistItems = finalItems,
            category = selectedCategory,
            tags = selectedTags,
            noteDateTime = dateTime,
            fallbackTitle = context.getString(R.string.note_convert_to_task)
        ) { newTaskId ->
            Toast.makeText(context, context.getString(R.string.note_converted_to_task_toast), Toast.LENGTH_SHORT).show()
            navController.navigate(Screen.TaskDetail.createRoute(newTaskId))
        }
    }

    fun openAttachedFile(fileName: String) {
        try {
            val file = viewModel.getFile(fileName)
            if (file != null && file.exists()) {
                val uri = viewModel.getFileUri(fileName)
                if (uri != null) {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.note_open_file)))
                } else {
                    Toast.makeText(context, context.getString(R.string.note_file_open_error, ""), Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, context.getString(R.string.note_file_not_found), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.note_file_open_error, e.message ?: ""), Toast.LENGTH_SHORT).show()
        }
    }

    fun removeAttachedFile() {
        attachedFileName?.let { fileName ->
            viewModel.getFile(fileName)?.delete()
        }
        attachedFileName = null
        attachedFileDisplayName = null
    }

    BackHandler { handleBackNavigation() }

    val shortDateFormatter = remember(currentLocale) { DateTimeFormatter.ofPattern("d MMM yyyy", currentLocale) }
    val metaTimeFormatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { handleBackNavigation() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isPinned = !isPinned
                        }
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) stringResource(R.string.note_unpin) else stringResource(R.string.note_pin),
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = { saveAndClose() }) {
                        Icon(
                            imageVector = Icons.Default.Done,
                            contentDescription = stringResource(R.string.save),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.menu))
                        }
                        ModernPopupMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            ModernPopupMenuItem(
                                text = stringResource(R.string.note_convert_to_task),
                                icon = Icons.Default.AddTask,
                                onClick = {
                                    showOverflowMenu = false
                                    convertToTask()
                                }
                            )
                            ModernPopupMenuItem(
                                text = stringResource(R.string.note_templates_menu),
                                icon = Icons.Default.AutoAwesome,
                                onClick = {
                                    showOverflowMenu = false
                                    showTemplatesDialog = true
                                }
                            )
                            ModernPopupMenuItem(
                                text = stringResource(R.string.task_detail_share),
                                icon = Icons.Default.Share,
                                onClick = {
                                    showOverflowMenu = false
                                    shareCurrentNote()
                                }
                            )
                            ModernPopupMenuItem(
                                text = if (isCompleted) {
                                    stringResource(R.string.task_return_to_pending)
                                } else {
                                    stringResource(R.string.task_mark_done)
                                },
                                icon = if (isCompleted) Icons.Default.RadioButtonUnchecked else Icons.Default.CheckCircleOutline,
                                onClick = {
                                    showOverflowMenu = false
                                    isCompleted = !isCompleted
                                }
                            )
                            if (!uiState.isNewNote) {
                                ModernPopupMenuItem(
                                    text = stringResource(R.string.task_detail_export_task),
                                    icon = Icons.Default.FileDownload,
                                    onClick = {
                                        showOverflowMenu = false
                                        coroutineScope.launch {
                                            val exportText = viewModel.exportCurrentNote()
                                            if (exportText == null) {
                                                Toast.makeText(context, context.getString(R.string.note_export_failed), Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            val baseName = (uiState.note?.title ?: "note").ifBlank { "note" }
                                            val sanitized = baseName.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                                            val timestamp = LocalDateTime.now().format(exportNoteTimestampFormatter)
                                            pendingNoteExport = exportText
                                            noteExportLauncher.launch("${sanitized.ifBlank { "note" }}_$timestamp.txt")
                                        }
                                    }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                                ModernPopupMenuItem(
                                    text = stringResource(R.string.delete),
                                    icon = Icons.Default.DeleteOutline,
                                    isDestructive = true,
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            // Thumb-zone bottom document toolbar (stays cleanly above keyboard & nav bar)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    AnimatedVisibility(visible = !isChecklist) {
                        Column {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item(key = "fmt_bold") {
                                    NoteFormatActionChip(
                                        label = "B",
                                        contentDescription = stringResource(R.string.note_format_bold),
                                        bold = true,
                                        onClick = {
                                            applyFormatting(
                                                NoteFormattingHelper.wrapSelection(
                                                    content.text,
                                                    content.selection.start,
                                                    content.selection.end,
                                                    "**"
                                                )
                                            )
                                        }
                                    )
                                }
                                item(key = "fmt_heading") {
                                    NoteFormatActionChip(
                                        label = "H",
                                        contentDescription = stringResource(R.string.note_format_heading),
                                        bold = true,
                                        onClick = {
                                            applyFormatting(
                                                NoteFormattingHelper.toggleLinePrefix(
                                                    content.text,
                                                    content.selection.start,
                                                    "## "
                                                )
                                            )
                                        }
                                    )
                                }
                                item(key = "fmt_bullet") {
                                    NoteFormatActionChip(
                                        label = "•",
                                        contentDescription = stringResource(R.string.note_format_bullet),
                                        onClick = {
                                            applyFormatting(
                                                NoteFormattingHelper.toggleLinePrefix(
                                                    content.text,
                                                    content.selection.start,
                                                    "• "
                                                )
                                            )
                                        }
                                    )
                                }
                                item(key = "fmt_timestamp") {
                                    NoteFormatActionChip(
                                        label = "🕒",
                                        contentDescription = stringResource(R.string.note_format_timestamp),
                                        onClick = {
                                            applyFormatting(
                                                NoteFormattingHelper.insertTimestamp(
                                                    content.text,
                                                    content.selection.start
                                                )
                                            )
                                        }
                                    )
                                }
                                item(key = "fmt_divider") {
                                    NoteFormatActionChip(
                                        label = "—",
                                        contentDescription = stringResource(R.string.note_format_divider),
                                        onClick = {
                                            applyFormatting(
                                                NoteFormattingHelper.insertDivider(
                                                    content.text,
                                                    content.selection.start
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilledTonalIconToggleButton(
                                checked = isChecklist,
                                onCheckedChange = { toggleChecklistMode() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Checklist,
                                    contentDescription = stringResource(R.string.checklist),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            VoiceInputButton(
                                prompt = stringResource(R.string.voice_input_prompt_note),
                                onResult = { spoken ->
                                    val clean = spoken.trim()
                                    if (clean.isNotEmpty()) {
                                        if (isChecklist) {
                                            checklistItems.add(ChecklistItem(UUID.randomUUID().toString(), clean, false))
                                        } else {
                                            val next = if (content.text.isBlank()) clean else "${content.text}\n$clean"
                                            content = TextFieldValue(next, TextRange(next.length))
                                        }
                                    }
                                }
                            )

                            IconButton(onClick = { filePickerLauncher.launch("*/*") }) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = stringResource(R.string.note_attach_file),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = stringResource(R.string.select_date),
                                    tint = if (dateTime != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = { convertToTask() },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddTask,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.quick_add_tab_task),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Seamless large document title
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.note_title_placeholder),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                },
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                trailingIcon = {
                    VoiceInputButton(
                        prompt = stringResource(R.string.voice_input_prompt_note),
                        onResult = { spoken ->
                            title = if (title.isBlank()) spoken else "$title $spoken"
                        }
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            // Compact contextual Meta-Pills Strip (Category, Date with clear, Pinned/Completed badges)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "meta_category") {
                    val cat = selectedCategory
                    val catContent = cat?.let { CategoryColorPalette.adaptiveContentColor(it.color, isDark) }
                        ?: MaterialTheme.colorScheme.onSurfaceVariant
                    val catContainer = cat?.let { CategoryColorPalette.adaptiveContainerColor(it.color, isDark) }
                        ?: MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)

                    Surface(
                        onClick = { categoryMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = catContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (cat != null) {
                                CategoryIcon(iconKey = cat.icon, tint = catContent, size = 15.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, tint = catContent, modifier = Modifier.size(15.dp))
                            }
                            Text(
                                text = cat?.name ?: stringResource(R.string.category_none),
                                style = MaterialTheme.typography.labelLarge,
                                color = catContent,
                                maxLines = 1
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = catContent, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                item(key = "meta_date") {
                    InputChip(
                        selected = dateTime != null,
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                text = dateTime?.format(shortDateFormatter) ?: stringResource(R.string.select_date),
                                maxLines = 1
                            )
                        },
                        trailingIcon = if (dateTime != null) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.note_clear_date),
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable { dateTime = null }
                                )
                            }
                        } else null
                    )
                }

                if (isCompleted) {
                    item(key = "meta_completed") {
                        Surface(
                            onClick = { isCompleted = false },
                            shape = RoundedCornerShape(12.dp),
                            color = CompletedColor.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CompletedColor, modifier = Modifier.size(14.dp))
                                Text(
                                    text = stringResource(R.string.task_status_completed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CompletedColor
                                )
                            }
                        }
                    }
                }
            }

            // Compact #tags bar
            TagEditorSection(
                selectedTags = selectedTags,
                suggestedTags = uiState.suggestedTags,
                onTagsChanged = { selectedTags = it },
                compact = true
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // Quick Templates strip for a brand-new empty note
            val showQuickTemplates = uiState.isNewNote &&
                title.isBlank() &&
                content.text.isBlank() &&
                checklistItems.isEmpty()
            AnimatedVisibility(visible = showQuickTemplates) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.note_templates_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(templates, key = { it.id }) { tpl ->
                            Surface(
                                onClick = { applyTemplate(tpl) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = tpl.emoji, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = tpl.chipLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Document Canvas OR Upgraded Borderless Checklist
            if (isChecklist) {
                val progress = SubtasksHelper.progress(checklistItems)
                if (progress.hasItems) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.task_detail_subtasks_progress, progress.completed, progress.total),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (progress.completed == progress.total) CompletedColor else MaterialTheme.colorScheme.primary
                            )
                            if (progress.completed > 0) {
                                TextButton(
                                    onClick = {
                                        val remaining = NoteActionsHelper.removeCompletedItems(checklistItems.toList())
                                        checklistItems.clear()
                                        checklistItems.addAll(remaining)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.note_checklist_clear_completed),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (progress.completed == progress.total) CompletedColor else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }

                checklistItems.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (item.isChecked) CompletedColor else Color.Transparent)
                                .border(
                                    width = 1.8.dp,
                                    color = if (item.isChecked) CompletedColor else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    checklistItems[index] = item.copy(isChecked = !item.isChecked)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isChecked) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                        TextField(
                            value = item.text,
                            onValueChange = { updatedText -> checklistItems[index] = item.copy(text = updatedText) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { checklistItems.removeAt(index) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.delete_item),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                val addItemAction: () -> Unit = {
                    val trimmed = newChecklistItemText.trim()
                    if (trimmed.isNotEmpty()) {
                        checklistItems.add(ChecklistItem(UUID.randomUUID().toString(), trimmed, false))
                        newChecklistItemText = ""
                    }
                }
                OutlinedTextField(
                    value = newChecklistItemText,
                    onValueChange = { newChecklistItemText = it },
                    placeholder = { Text(stringResource(R.string.note_checklist_add_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (newChecklistItemText.isNotBlank()) {
                                IconButton(onClick = addItemAction) {
                                    Icon(Icons.Default.Check, contentDescription = stringResource(R.string.add_item))
                                }
                            }
                            VoiceInputButton(
                                prompt = stringResource(R.string.note_checklist_add_placeholder),
                                onResult = { spoken ->
                                    val clean = spoken.trim()
                                    if (clean.isNotEmpty()) {
                                        checklistItems.add(ChecklistItem(UUID.randomUUID().toString(), clean, false))
                                    }
                                }
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { addItemAction() }),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Seamless borderless text document canvas with inline voice dictation mic
                Box(modifier = Modifier.fillMaxWidth()) {
                    TextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.note_body_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 40.dp)
                            .heightIn(min = 240.dp),
                        minLines = 8,
                        maxLines = Int.MAX_VALUE
                    )
                    VoiceInputButton(
                        prompt = stringResource(R.string.voice_input_prompt_note),
                        onResult = { spoken ->
                            val clean = spoken.trim()
                            if (clean.isNotEmpty()) {
                                val pos = content.selection.end.coerceIn(0, content.text.length)
                                val needsSpace = pos > 0 && !content.text[pos - 1].isWhitespace()
                                val insert = (if (needsSpace) " " else "") + clean
                                val nextText = content.text.substring(0, pos) + insert + content.text.substring(pos)
                                val nextCursor = pos + insert.length
                                content = TextFieldValue(nextText, TextRange(nextCursor))
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp)
                    )
                }
            }

            // Clickable detected URLs, phone numbers, and emails
            val linksSourceText = if (isChecklist) {
                checklistItems.joinToString("\n") { it.text }
            } else {
                content.text
            }
            DetectedLinksBar(sourceText = linksSourceText)

            // Attached file preview card (only shown when a file is attached)
            if (attachedFileName != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { openAttachedFile(attachedFileName!!) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachedFileDisplayName ?: stringResource(R.string.file_default_name),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.note_click_to_open),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { removeAttachedFile() }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.note_delete_file),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Localized timestamps
            if (!uiState.isNewNote && uiState.note != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(
                            R.string.note_meta_created,
                            uiState.note!!.createdAt.format(metaTimeFormatter)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.note_meta_updated,
                            uiState.note!!.updatedAt.format(metaTimeFormatter)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (categoryMenuExpanded) {
        val categoryOptions = buildList {
            add(
                ModernPickerOption<Category?>(
                    value = null,
                    label = stringResource(R.string.category_none),
                    isSelected = selectedCategory == null,
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
            )
            uiState.categories.forEach { cat ->
                add(
                    ModernPickerOption<Category?>(
                        value = cat,
                        label = cat.name,
                        isSelected = selectedCategory?.id == cat.id,
                        leadingContent = {
                            CategoryAvatar(
                                colorHex = cat.color,
                                iconKey = cat.icon,
                                size = 32.dp,
                                iconSize = 18.dp
                            )
                        }
                    )
                )
            }
        }
        ModernPickerSheet(
            title = stringResource(R.string.task_category),
            options = categoryOptions,
            onSelect = { selectedCategory = it },
            onDismiss = { categoryMenuExpanded = false },
            footerActionLabel = stringResource(R.string.category_quick_new_item),
            onFooterActionClick = { showCreateCategorySheet = true }
        )
    }

    if (showCreateCategorySheet) {
        CategoryEditorBottomSheet(
            category = null,
            defaultForTasks = false,
            defaultForNotes = true,
            showSmartDefaults = true,
            onDismiss = { showCreateCategorySheet = false },
            onSave = { draft ->
                showCreateCategorySheet = false
                viewModel.createQuickCategory(draft) { created ->
                    selectedCategory = created
                }
            }
        )
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            title = { Text(stringResource(R.string.unsaved_changes_title)) },
            text = { Text(stringResource(R.string.unsaved_changes_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showUnsavedChangesDialog = false
                    saveAndClose()
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showUnsavedChangesDialog = false
                        navController.popBackStack()
                    }) {
                        Text(stringResource(R.string.dont_save))
                    }
                    TextButton(onClick = { showUnsavedChangesDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text(stringResource(R.string.note_delete_confirm_title)) },
            text = { Text(stringResource(R.string.note_delete_confirm_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteNote()
                        navController.popBackStack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showTemplatesDialog) {
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.note_templates_label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    templates.forEach { tpl ->
                        Surface(
                            onClick = {
                                showTemplatesDialog = false
                                applyTemplate(tpl)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(text = tpl.emoji, style = MaterialTheme.typography.titleMedium)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.chipLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatesDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val selected = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                        dateTime = selected.atStartOfDay()
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }
}

private fun buildContent(isChecklist: Boolean, content: String, items: List<ChecklistItem>): String {
    return if (isChecklist) {
        sanitizedChecklist(items).joinToString("\n") { "${it.isChecked},${it.text}" }
    } else {
        content
    }
}

private fun sanitizedChecklist(items: List<ChecklistItem>): List<ChecklistItem> =
    items.filter { it.text.isNotBlank() }.map { item ->
        if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
    }

private fun parseLegacyChecklist(content: String): List<ChecklistItem> =
    content.lines()
        .mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split(",")
            val checked = parts.getOrNull(0)?.toBooleanStrictOrNull() ?: false
            val text = parts.getOrNull(1) ?: parts.lastOrNull() ?: ""
            ChecklistItem(UUID.randomUUID().toString(), text, checked)
        }

@Composable
private fun NoteFormatActionChip(
    label: String,
    contentDescription: String,
    bold: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics { this.contentDescription = contentDescription }
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 36.dp, minHeight = 30.dp)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
