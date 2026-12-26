package com.dailyflow.app.ui.screen

import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Category
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CategoryIconRegistry
import com.dailyflow.app.ui.theme.CategoryVisualMath
import com.dailyflow.app.ui.viewmodel.CategoryManagementViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementScreen(
    navController: NavController,
    viewModel: CategoryManagementViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()
    val filterType by viewModel.filterType.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    val context = LocalContext.current

    val isRussian = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val locale = if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
        locale.language.equals("ru", ignoreCase = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.category_management_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.addStarterCategories(isRussian) { added ->
                                val msg = if (added > 0) {
                                    context.getString(R.string.category_starter_added, added)
                                } else {
                                    context.getString(R.string.category_starter_already_present)
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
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
            FloatingActionButton(onClick = {
                categoryToEdit = null
                showDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_category))
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = showArchived, onCheckedChange = { viewModel.toggleShowArchived(it) })
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.show_archived_categories))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterType == CategoryFilterType.ALL,
                    onClick = { viewModel.setFilterType(CategoryFilterType.ALL) },
                    label = { Text(stringResource(R.string.filter_categories_all)) }
                )
                FilterChip(
                    selected = filterType == CategoryFilterType.FOR_TASKS,
                    onClick = { viewModel.setFilterType(CategoryFilterType.FOR_TASKS) },
                    label = { Text(stringResource(R.string.filter_categories_tasks)) }
                )
                FilterChip(
                    selected = filterType == CategoryFilterType.FOR_NOTES,
                    onClick = { viewModel.setFilterType(CategoryFilterType.FOR_NOTES) },
                    label = { Text(stringResource(R.string.filter_categories_notes)) }
                )
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(categories, key = { it.id }) { category ->
                    CategoryItem(category = category, onClick = {
                        categoryToEdit = category
                        showDialog = true
                    })
                }
            }
        }
    }

    if (showDialog) {
        CategoryEditDialog(
            category = categoryToEdit,
            onDismiss = { showDialog = false },
            onSave = { id, name, color, icon, forTasks, forNotes ->
                viewModel.saveCategory(id, name.trim(), color, icon, forTasks, forNotes)
                showDialog = false
            },
            onArchive = {
                viewModel.archiveCategory(it)
                showDialog = false
            },
            onUnarchive = {
                viewModel.unarchiveCategory(it)
                showDialog = false
            }
        )
    }
}

@Composable
fun CategoryItem(category: Category, onClick: () -> Unit) {
    val alpha = if (category.isArchived) 0.5f else 1f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryAvatar(
                colorHex = category.color,
                iconKey = category.icon,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditDialog(
    category: Category?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, Boolean, Boolean) -> Unit,
    onArchive: (String) -> Unit,
    onUnarchive: (String) -> Unit
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var selectedColor by remember { mutableStateOf(category?.color ?: CategoryColorPalette.colors.first()) }
    var selectedIcon by remember { mutableStateOf(category?.icon ?: "work") }
    var forTasks by remember { mutableStateOf(category?.forTasks ?: true) }
    var forNotes by remember { mutableStateOf(category?.forNotes ?: true) }
    var iconTabIndex by remember {
        mutableStateOf(if (CategoryVisualMath.isEmojiKey(category?.icon)) 1 else 0)
    }
    var customEmojiText by remember {
        mutableStateOf(CategoryVisualMath.extractEmoji(category?.icon) ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryAvatar(
                    colorHex = selectedColor,
                    iconKey = selectedIcon,
                    size = 36.dp,
                    iconSize = 18.dp
                )
                Text(
                    if (category == null) stringResource(R.string.new_category)
                    else stringResource(R.string.edit_category)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.category_color),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryColorPalette.colors.forEach { colorString ->
                        ColorCircle(colorString, selectedColor) { selectedColor = it }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = iconTabIndex == 0,
                        onClick = { iconTabIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text(stringResource(R.string.category_icons_tab)) }
                    )
                    SegmentedButton(
                        selected = iconTabIndex == 1,
                        onClick = { iconTabIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text(stringResource(R.string.category_emoji_tab)) }
                    )
                }

                if (iconTabIndex == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CategoryIconRegistry.allIcons.forEach { item ->
                                IconSelector(item.key, item.vector, selectedIcon) { selectedIcon = it }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = customEmojiText,
                            onValueChange = { value ->
                                val trimmed = value.trim()
                                customEmojiText = trimmed.take(4)
                                if (trimmed.isNotEmpty()) {
                                    selectedIcon = CategoryVisualMath.encodeEmoji(customEmojiText)
                                }
                            },
                            placeholder = { Text(stringResource(R.string.category_emoji_custom_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategoryIconRegistry.curatedEmojis.forEach { emoji ->
                                    val encoded = CategoryVisualMath.encodeEmoji(emoji)
                                    val isSelected = selectedIcon == encoded
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 0.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                selectedIcon = encoded
                                                customEmojiText = emoji
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emoji, fontSize = 19.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = forTasks, onCheckedChange = { forTasks = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.category_for_tasks))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = forNotes, onCheckedChange = { forNotes = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.category_for_notes))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(category?.id, name, selectedColor, selectedIcon, forTasks, forNotes) }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row {
                if (category?.isArchived == true) {
                    TextButton(onClick = { onUnarchive(category.id) }) {
                        Text(stringResource(R.string.unarchive_category))
                    }
                } else if (category != null) {
                    TextButton(onClick = { onArchive(category.id) }) {
                        Text(stringResource(R.string.archive_category))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

@Composable
fun ColorCircle(colorString: String, selectedColor: String, onColorSelected: (String) -> Unit) {
    val isSelected = selectedColor.equals(colorString, ignoreCase = true)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(CategoryColorPalette.parseColor(colorString))
            .clickable { onColorSelected(colorString) }
            .border(
                width = if (isSelected) 2.5.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = CircleShape
            )
    )
}

@Composable
fun IconSelector(iconName: String, iconVector: ImageVector, selectedIcon: String, onIconSelected: (String) -> Unit) {
    val isSelected = selectedIcon == iconName
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape
            )
            .clickable { onIconSelected(iconName) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = iconName,
            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}
