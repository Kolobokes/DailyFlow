package com.dailyflow.app.ui.screen

import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.components.CategoryEditorBottomSheet
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.viewmodel.CategoryItemUi
import com.dailyflow.app.ui.viewmodel.CategoryManagementViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementScreen(
    navController: NavController,
    viewModel: CategoryManagementViewModel = hiltViewModel()
) {
    val categoryItems by viewModel.categoryItems.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState()
    val writableCalendars by viewModel.writableCalendars.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()
    val filterType by viewModel.filterType.collectAsState()

    var showEditorSheet by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    var categoryPendingDelete by remember { mutableStateOf<CategoryItemUi?>(null) }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background

    val isRussian = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val locale = if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
        locale.language.equals("ru", ignoreCase = true)
    }

    val triggerAddStarter: () -> Unit = {
        viewModel.addStarterCategories(isRussian) { added ->
            val msg = if (added > 0) {
                context.getString(R.string.category_starter_added, added)
            } else {
                context.getString(R.string.category_starter_already_present)
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = scaffoldBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.category_management_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scaffoldBg),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    TextButton(onClick = triggerAddStarter) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.category_add_starter_pack))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    categoryToEdit = null
                    showEditorSheet = true
                },
                shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_category)) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Expressive Filter Chips Row (Scope + Archive toggle)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = filterType == CategoryFilterType.ALL,
                        onClick = { viewModel.setFilterType(CategoryFilterType.ALL) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filter_categories_all)) }
                    )
                }
                item {
                    FilterChip(
                        selected = filterType == CategoryFilterType.FOR_TASKS,
                        onClick = { viewModel.setFilterType(CategoryFilterType.FOR_TASKS) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filter_categories_tasks)) }
                    )
                }
                item {
                    FilterChip(
                        selected = filterType == CategoryFilterType.FOR_NOTES,
                        onClick = { viewModel.setFilterType(CategoryFilterType.FOR_NOTES) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filter_categories_notes)) }
                    )
                }
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = { viewModel.toggleShowArchived(!showArchived) },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.category_archived_badge)) }
                    )
                }
            }

            if (categoryItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.category_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.category_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        FilledTonalButton(
                            onClick = triggerAddStarter,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.category_add_starter_pack))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp)
                ) {
                    itemsIndexed(categoryItems, key = { _, item -> item.category.id }) { index, item ->
                        val linkedCalendarName = item.category.defaultCalendarId?.let { calId ->
                            writableCalendars.find { it.id == calId }?.displayName
                        }
                        CategoryManagementCard(
                            item = item,
                            linkedCalendarName = linkedCalendarName,
                            canMoveUp = index > 0 && !item.category.isArchived,
                            canMoveDown = index < categoryItems.lastIndex && !item.category.isArchived,
                            onClick = {
                                categoryToEdit = item.category
                                showEditorSheet = true
                            },
                            onMoveUp = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.moveCategory(item.category.id, moveUp = true)
                            },
                            onMoveDown = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.moveCategory(item.category.id, moveUp = false)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        CategoryEditorBottomSheet(
            category = categoryToEdit,
            writableCalendars = writableCalendars,
            showSmartDefaults = true,
            onDismiss = { showEditorSheet = false },
            onSave = { draft ->
                viewModel.saveCategory(draft)
                showEditorSheet = false
            },
            onArchive = { id ->
                viewModel.archiveCategory(id)
                showEditorSheet = false
            },
            onUnarchive = { id ->
                viewModel.unarchiveCategory(id)
                showEditorSheet = false
            },
            onRequestDelete = { cat ->
                showEditorSheet = false
                val uiItem = categoryItems.find { it.category.id == cat.id } ?: CategoryItemUi(cat)
                categoryPendingDelete = uiItem
            }
        )
    }

    categoryPendingDelete?.let { pending ->
        val replacementOptions = remember(allCategories, pending.category.id) {
            allCategories.filter { !it.isArchived && it.id != pending.category.id }
        }
        DeleteCategoryReassignDialog(
            item = pending,
            replacementOptions = replacementOptions,
            onDismiss = { categoryPendingDelete = null },
            onConfirmDelete = { targetCategoryId ->
                viewModel.deleteCategory(pending.category.id, targetCategoryId)
                categoryPendingDelete = null
            }
        )
    }
}

@Composable
private fun CategoryManagementCard(
    item: CategoryItemUi,
    linkedCalendarName: String?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val category = item.category
    val alpha = if (category.isArchived) 0.58f else 1f
    val accent = remember(category.color) { CategoryColorPalette.parseColor(category.color) }
    val hasItems = item.taskCount > 0 || item.noteCount > 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryAvatar(
                colorHex = category.color,
                iconKey = category.icon,
                size = 44.dp,
                iconSize = 22.dp,
                circular = false
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (category.isArchived) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = stringResource(R.string.category_archived_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (hasItems) {
                        stringResource(R.string.category_counts_format, item.taskCount, item.noteCount)
                    } else {
                        stringResource(R.string.category_counts_empty)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (category.forTasks) {
                        ScopeMiniPill(stringResource(R.string.filter_categories_tasks))
                    }
                    if (category.forNotes) {
                        ScopeMiniPill(stringResource(R.string.filter_categories_notes))
                    }
                    category.defaultDurationMinutes?.let { mins ->
                        ScopeMiniPill("⏱ ${mins}m")
                    }
                    if (!linkedCalendarName.isNullOrBlank()) {
                        ScopeMiniPill("📅 $linkedCalendarName")
                    }
                }
            }

            // Reorder controls
            if (!category.isArchived) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.category_move_up),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.category_move_down),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeMiniPill(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DeleteCategoryReassignDialog(
    item: CategoryItemUi,
    replacementOptions: List<Category>,
    onDismiss: () -> Unit,
    onConfirmDelete: (targetCategoryId: String?) -> Unit
) {
    val hasLinkedItems = item.taskCount > 0 || item.noteCount > 0
    var selectedTargetId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(stringResource(R.string.category_delete_title, item.category.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasLinkedItems) {
                        stringResource(
                            R.string.category_delete_reassign_message,
                            item.taskCount,
                            item.noteCount
                        )
                    } else {
                        stringResource(R.string.category_delete_empty_message)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )

                if (hasLinkedItems) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTargetId = null }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedTargetId == null,
                                onClick = { selectedTargetId = null }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.category_delete_leave_uncategorized))
                        }

                        replacementOptions.take(6).forEach { target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTargetId = target.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedTargetId == target.id,
                                    onClick = { selectedTargetId = target.id }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                CategoryAvatar(
                                    colorHex = target.color,
                                    iconKey = target.icon,
                                    size = 24.dp,
                                    iconSize = 14.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.category_delete_move_to, target.name),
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
            Button(
                onClick = { onConfirmDelete(selectedTargetId) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(stringResource(R.string.category_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
