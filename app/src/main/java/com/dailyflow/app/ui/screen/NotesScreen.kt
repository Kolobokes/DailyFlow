package com.dailyflow.app.ui.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.ui.components.ActiveFilterPillData
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.components.CategoryBadgePill
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.CompactFilterBar
import com.dailyflow.app.ui.components.FilterSheetSection
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.ModernActionSheet
import com.dailyflow.app.ui.components.ModernQuickAction
import com.dailyflow.app.ui.components.ModernSheetAction
import com.dailyflow.app.ui.components.QuickFilterChipData
import com.dailyflow.app.ui.components.TagPillsRow
import com.dailyflow.app.ui.components.UnifiedFilterBottomSheet
import com.dailyflow.app.ui.components.UnifiedSearchField
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CompletedColor
import com.dailyflow.app.ui.viewmodel.NotesViewModel
import com.dailyflow.app.util.FilterStateHelper
import com.dailyflow.app.util.NoteActionsHelper
import com.dailyflow.app.util.NoteTypeFilter
import com.dailyflow.app.util.SubtasksHelper
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(navController: NavController) {
    val viewModel: NotesViewModel = hiltViewModel()
    val filteredNotes by viewModel.filteredNotes.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val categoryNoteCounts by viewModel.categoryNoteCounts.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val showCompleted by viewModel.showCompleted.collectAsState()
    val noteTypeFilter by viewModel.noteTypeFilter.collectAsState()
    val pinnedOnly by viewModel.pinnedOnly.collectAsState()
    val hasDateFilter = viewModel.hasDateFilter

    var showSearchBar by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val darkTheme = isAppInDarkTheme()

    val activeFilterCount = remember(selectedCategoryId, selectedTag, noteTypeFilter, showCompleted, pinnedOnly) {
        FilterStateHelper.countActiveNoteFilters(
            selectedCategoryId = selectedCategoryId,
            selectedTag = selectedTag,
            noteType = noteTypeFilter,
            showCompleted = showCompleted,
            pinnedOnly = pinnedOnly
        )
    }

    val quickChips = listOf(
        QuickFilterChipData(
            key = "pinned",
            label = stringResource(R.string.notes_section_pinned),
            selected = pinnedOnly,
            icon = Icons.Default.PushPin,
            onClick = { viewModel.togglePinnedOnly() }
        ),
        QuickFilterChipData(
            key = "checklists",
            label = stringResource(R.string.filters_note_type_checklists),
            selected = noteTypeFilter == NoteTypeFilter.CHECKLISTS,
            icon = Icons.Default.Checklist,
            onClick = { viewModel.toggleChecklistsQuickFilter() }
        )
    )

    val activePills = buildList {
        if (noteTypeFilter == NoteTypeFilter.TEXT_ONLY) {
            add(
                ActiveFilterPillData(
                    key = "type_text",
                    label = stringResource(R.string.filters_note_type_text),
                    onRemove = { viewModel.setNoteTypeFilter(NoteTypeFilter.ALL) }
                )
            )
        }
        if (!selectedTag.isNullOrBlank()) {
            add(
                ActiveFilterPillData(
                    key = "note_tag_$selectedTag",
                    label = "#$selectedTag",
                    onRemove = { viewModel.clearTag() }
                )
            )
        }
        if (showCompleted) {
            add(
                ActiveFilterPillData(
                    key = "note_show_completed",
                    label = stringResource(R.string.show_completed),
                    onRemove = { viewModel.toggleShowCompleted(false) }
                )
            )
        }
    }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val previousEntry = navController.previousBackStackEntry
    val showBackButton = hasDateFilter || (previousEntry != null && previousEntry.destination.route == Screen.Home.route)

    val (pinnedNotes, otherNotes) = remember(filteredNotes) {
        NoteActionsHelper.partitionPinned(filteredNotes)
    }

    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background

    Scaffold(
        containerColor = scaffoldBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_notes),
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scaffoldBg),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (showSearchBar && searchQuery.isNotEmpty()) {
                                viewModel.updateSearchQuery("")
                            }
                            showSearchBar = !showSearchBar
                        }
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = stringResource(R.string.notes_search_hint),
                            tint = if (showSearchBar || searchQuery.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val categoryId = selectedCategoryId?.takeIf { it.isNotBlank() }
                    navController.navigate(Screen.NoteDetail.createRoute(null, categoryId))
                },
                shape = RoundedCornerShape(20.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_note), fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            UnifiedSearchField(
                visible = showSearchBar,
                query = searchQuery,
                placeholder = stringResource(R.string.notes_search_hint),
                onQueryChange = { viewModel.updateSearchQuery(it) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            CompactFilterBar(
                activeFilterCount = activeFilterCount,
                onOpenFilters = { showFilterSheet = true },
                onResetAll = { viewModel.resetAllFilters() },
                quickChips = quickChips,
                activePills = activePills,
                contentPadding = PaddingValues(horizontal = 16.dp)
            )

            // Quick 1-tap Category Notebooks strip (always visible without opening filters)
            if (categories.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "quick_cat_all") {
                        FilterChip(
                            modifier = Modifier.height(34.dp),
                            selected = selectedCategoryId == null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.clearCategory()
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.filter_all), maxLines = 1) }
                        )
                    }
                    items(categories, key = { "quick_cat_${it.id}" }) { category ->
                        val count = categoryNoteCounts[category.id] ?: 0
                        val catContent = remember(category.color, darkTheme) {
                            CategoryColorPalette.adaptiveContentColor(category.color, darkTheme)
                        }
                        val catContainer = remember(category.color, darkTheme) {
                            CategoryColorPalette.adaptiveContainerColor(category.color, darkTheme)
                        }
                        FilterChip(
                            modifier = Modifier.height(34.dp),
                            selected = selectedCategoryId == category.id,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectCategory(category.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                CategoryIcon(
                                    iconKey = category.icon,
                                    tint = catContent,
                                    size = 15.dp
                                )
                            },
                            label = {
                                Text(
                                    text = if (count > 0) "${category.name} · $count" else category.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catContainer,
                                selectedLabelColor = catContent
                            )
                        )
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = if (searchQuery.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                stringResource(R.string.notes_empty_search)
                            } else {
                                stringResource(R.string.notes_empty_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp)
                ) {
                    if (pinnedNotes.isNotEmpty()) {
                        item(key = "header_pinned") {
                            NotesSectionLabel(
                                icon = Icons.Default.PushPin,
                                title = stringResource(R.string.notes_section_pinned)
                            )
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            val category = categories.find { it.id == note.categoryId }
                            NoteListItem(
                                note = note,
                                category = category,
                                onOpen = { navController.navigate(Screen.NoteDetail.createRoute(note.id)) },
                                onTogglePin = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleNotePinned(note)
                                },
                                onToggleComplete = { viewModel.toggleNoteCompleted(note) },
                                onConvertToTask = {
                                    viewModel.convertNoteToTask(
                                        note = note,
                                        category = category,
                                        fallbackTitle = context.getString(R.string.note_convert_to_task)
                                    ) { newTaskId ->
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.note_converted_to_task_toast),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        navController.navigate(Screen.TaskDetail.createRoute(newTaskId))
                                    }
                                },
                                onDelete = { viewModel.deleteNote(note) }
                            )
                        }
                        if (otherNotes.isNotEmpty()) {
                            item(key = "header_other") {
                                NotesSectionLabel(
                                    icon = Icons.Default.Description,
                                    title = stringResource(R.string.notes_section_other),
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }

                    items(otherNotes, key = { it.id }) { note ->
                        val category = categories.find { it.id == note.categoryId }
                        NoteListItem(
                            note = note,
                            category = category,
                            onOpen = { navController.navigate(Screen.NoteDetail.createRoute(note.id)) },
                            onTogglePin = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleNotePinned(note)
                            },
                            onToggleComplete = { viewModel.toggleNoteCompleted(note) },
                            onConvertToTask = {
                                viewModel.convertNoteToTask(
                                    note = note,
                                    category = category,
                                    fallbackTitle = context.getString(R.string.note_convert_to_task)
                                ) { newTaskId ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.note_converted_to_task_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    navController.navigate(Screen.TaskDetail.createRoute(newTaskId))
                                }
                            },
                            onDelete = { viewModel.deleteNote(note) }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        UnifiedFilterBottomSheet(
            title = stringResource(R.string.filters_sheet_title),
            activeFilterCount = activeFilterCount,
            resultCountText = stringResource(R.string.filters_show_results, filteredNotes.size),
            onReset = { viewModel.resetAllFilters() },
            onDismiss = { showFilterSheet = false }
        ) {
            FilterSheetSection(
                title = stringResource(R.string.filters_section_note_type),
                icon = Icons.Default.Description
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        NoteTypeFilter.ALL to stringResource(R.string.filters_note_type_all),
                        NoteTypeFilter.CHECKLISTS to stringResource(R.string.filters_note_type_checklists),
                        NoteTypeFilter.TEXT_ONLY to stringResource(R.string.filters_note_type_text)
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = noteTypeFilter == type,
                            onClick = { viewModel.setNoteTypeFilter(type) },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (categories.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_categories),
                    icon = Icons.AutoMirrored.Filled.Label
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { category ->
                            val count = categoryNoteCounts[category.id] ?: 0
                            val catContent = remember(category.color, darkTheme) {
                                CategoryColorPalette.adaptiveContentColor(category.color, darkTheme)
                            }
                            val catContainer = remember(category.color, darkTheme) {
                                CategoryColorPalette.adaptiveContainerColor(category.color, darkTheme)
                            }
                            FilterChip(
                                selected = selectedCategoryId == category.id,
                                onClick = { viewModel.selectCategory(category.id) },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    CategoryIcon(iconKey = category.icon, tint = catContent, size = 15.dp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catContainer,
                                    selectedLabelColor = catContent
                                ),
                                label = {
                                    Text(
                                        text = if (count > 0) "${category.name} · $count" else category.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (availableTags.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_tags),
                    icon = Icons.Default.Tag
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableTags.forEach { tag ->
                            FilterChip(
                                selected = selectedTag.equals(tag, ignoreCase = true),
                                onClick = { viewModel.toggleTag(tag) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("#$tag", maxLines = 1) }
                            )
                        }
                    }
                }
            }

            FilterSheetSection(
                title = stringResource(R.string.filters_section_display),
                icon = Icons.Default.Visibility
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.filters_pinned_only),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Switch(
                                checked = pinnedOnly,
                                onCheckedChange = { viewModel.setPinnedOnly(it) }
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.show_completed),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Switch(
                                checked = showCompleted,
                                onCheckedChange = { viewModel.toggleShowCompleted(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesSectionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteListItem(
    note: Note,
    category: Category?,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleComplete: () -> Unit,
    onConvertToTask: () -> Unit,
    onDelete: () -> Unit
) {
    val alpha = if (note.isCompleted) 0.62f else 1f
    val textDecoration = if (note.isCompleted) TextDecoration.LineThrough else null
    val darkTheme = isAppInDarkTheme()
    val hasBg = LocalHasActiveBackground.current
    var showMenu by remember { mutableStateOf(false) }

    val accentColor = remember(category?.color) {
        category?.color?.let { CategoryColorPalette.parseColor(it) }
    } ?: MaterialTheme.colorScheme.primary

    val cardBg = remember(category?.color, darkTheme, hasBg) {
        category?.color?.let { CategoryColorPalette.adaptiveContainerColor(it, darkTheme) }
            ?: if (hasBg) {
                Color.Unspecified
            } else {
                Color.Unspecified
            }
    }.let { resolved ->
        if (resolved == Color.Unspecified) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (hasBg) 0.88f else 1f)
        } else {
            resolved
        }
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy") }
    val checklistProgress = remember(note.isChecklist, note.checklistItems) {
        if (note.isChecklist) SubtasksHelper.progress(note.checklistItems) else SubtasksHelper.progress(emptyList())
    }

    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showMenu = true
                }
            ),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (note.isPinned) accentColor.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.18f)
        ),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row: Pin + Title + Overflow Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.note_pinned_badge),
                        tint = accentColor,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = note.title.ifBlank { stringResource(R.string.note_title_placeholder) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textDecoration = textDecoration,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Body preview (Checklist with progress OR clean 3-line text snippet)
            if (note.isChecklist) {
                val items = note.checklistItems.orEmpty()
                if (checklistProgress.hasItems) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { checklistProgress.fraction },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (checklistProgress.completed == checklistProgress.total) CompletedColor else accentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Text(
                            text = "${checklistProgress.completed}/${checklistProgress.total}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (checklistProgress.completed == checklistProgress.total) CompletedColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (items.isEmpty()) {
                    if (note.content.isNotBlank()) {
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = textDecoration,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        items.take(4).forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isChecked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (item.isChecked) CompletedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else textDecoration,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (items.size > 4) {
                            Text(
                                text = "+${items.size - 4}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (note.content.isNotBlank()) {
                Text(
                    text = note.content.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = textDecoration,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            if (note.tags.isNotEmpty()) {
                TagPillsRow(
                    tags = note.tags,
                    maxVisible = 4,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            // Footer metadata row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    category?.let {
                        CategoryBadgePill(
                            name = it.name,
                            colorHex = it.color,
                            iconKey = it.icon
                        )
                    }
                    if (!note.attachedFileUri.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    note.dateTime?.let {
                        Text(
                            text = stringResource(R.string.note_meta_due, it.format(dateFormatter)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = stringResource(R.string.note_meta_created, note.createdAt.format(dateFormatter)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showMenu) {
        val subtitleParts = buildList {
            category?.name?.let { add(it) }
            if (checklistProgress.hasItems) {
                add(stringResource(R.string.task_detail_subtasks_progress, checklistProgress.completed, checklistProgress.total))
            }
        }
        ModernActionSheet(
            title = note.title.ifBlank { stringResource(R.string.note_title_placeholder) },
            subtitle = subtitleParts.joinToString(" · ").ifBlank { null },
            leadingBadge = category?.let { cat ->
                {
                    CategoryAvatar(
                        colorHex = cat.color,
                        iconKey = cat.icon,
                        size = 38.dp,
                        iconSize = 20.dp
                    )
                }
            },
            quickActions = listOf(
                ModernQuickAction(
                    label = if (note.isPinned) stringResource(R.string.note_unpin) else stringResource(R.string.note_pin),
                    icon = if (note.isPinned) Icons.Outlined.PushPin else Icons.Default.PushPin,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onTogglePin
                ),
                ModernQuickAction(
                    label = stringResource(R.string.quick_add_tab_task),
                    icon = Icons.Default.AddTask,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onConvertToTask
                ),
                ModernQuickAction(
                    label = if (note.isCompleted) {
                        stringResource(R.string.task_detail_status_chip_pending)
                    } else {
                        stringResource(R.string.task_detail_status_chip_completed)
                    },
                    icon = if (note.isCompleted) Icons.Default.RadioButtonUnchecked else Icons.Default.Check,
                    containerColor = if (note.isCompleted) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        CompletedColor.copy(alpha = 0.18f)
                    },
                    contentColor = if (note.isCompleted) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        CompletedColor
                    },
                    onClick = onToggleComplete
                )
            ),
            destructiveAction = ModernSheetAction(
                label = stringResource(R.string.delete),
                icon = Icons.Default.DeleteOutline,
                onClick = onDelete
            ),
            onDismiss = { showMenu = false }
        )
    }
}
