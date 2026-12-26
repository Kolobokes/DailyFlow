package com.dailyflow.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.dailyflow.app.data.model.Note
import com.dailyflow.app.data.model.Category
import androidx.compose.foundation.shape.RoundedCornerShape
import com.dailyflow.app.ui.components.CategoryBadgePill
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.TagPillsRow
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.viewmodel.NotesViewModel
import java.time.format.DateTimeFormatter
import androidx.compose.ui.res.stringResource
import com.dailyflow.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(navController: NavController) {
    val viewModel: NotesViewModel = hiltViewModel()
    val filteredNotes by viewModel.filteredNotes.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val categoryNoteCounts by viewModel.categoryNoteCounts.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val showCompleted by viewModel.showCompleted.collectAsState()
    val hasDateFilter = viewModel.hasDateFilter
    var menuExpanded by remember { mutableStateOf(false) }
    
    val backStackEntry by navController.currentBackStackEntryAsState()
    val previousEntry = navController.previousBackStackEntry
    val showBackButton = hasDateFilter || (previousEntry != null && previousEntry.destination.route == Screen.Home.route)

    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background

    Scaffold(
        containerColor = scaffoldBg,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_notes)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scaffoldBg),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.menu))
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.show_completed)) },
                                onClick = { viewModel.toggleShowCompleted(!showCompleted) },
                                trailingIcon = { Switch(checked = showCompleted, onCheckedChange = null) }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { 
                val categoryId = if (selectedCategoryId != null && selectedCategoryId != "") selectedCategoryId else null
                navController.navigate(Screen.NoteDetail.createRoute(null, categoryId)) 
            }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_note))
            }
        }
    ) { paddingValues ->
        Column(modifier = Modifier
            .fillMaxSize()
            .padding(top = paddingValues.calculateTopPadding())) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        modifier = Modifier.height(32.dp),
                        selected = selectedCategoryId == null,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text(stringResource(R.string.filter_all), maxLines = 1) }
                    )
                }
                items(categories) { category ->
                    val darkTheme = isAppInDarkTheme()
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
                        onClick = { viewModel.selectCategory(category.id) },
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
                            selectedLabelColor = catContent,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            if (availableTags.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(availableTags, key = { "note_tag_${it.lowercase()}" }) { tag ->
                        FilterChip(
                            selected = selectedTag.equals(tag, ignoreCase = true),
                            onClick = { viewModel.toggleTag(tag) },
                            shape = RoundedCornerShape(10.dp),
                            label = { Text("#$tag", maxLines = 1) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredNotes) { note ->
                    NoteListItem(note = note, category = categories.find { it.id == note.categoryId }, navController = navController)
                }
            }
        }
    }
}

@Composable
fun NoteListItem(note: Note, category: Category?, navController: NavController) {
    val alpha = if (note.isCompleted) 0.6f else 1f
    val textDecoration = if (note.isCompleted) TextDecoration.LineThrough else null

    val darkTheme = isAppInDarkTheme()
    val cardBg = remember(category?.color, darkTheme) {
        category?.color?.let { CategoryColorPalette.adaptiveContainerColor(it, darkTheme) }
    } ?: MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clickable { navController.navigate(Screen.NoteDetail.createRoute(note.id)) },
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textDecoration = textDecoration)
            
            Spacer(modifier = Modifier.height(8.dp))
            
            if (note.isChecklist) {
                val items = note.checklistItems
                if (items.isNullOrEmpty()) {
                    Text(text = note.content, style = MaterialTheme.typography.bodyMedium, maxLines = 5, textDecoration = textDecoration)
                } else {
                    items.take(5).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (item.isChecked) Icons.Default.Done else Icons.Default.Circle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else textDecoration
                            )
                        }
                    }
                    if (items.size > 5) {
                        Text("…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Text(text = note.content, style = MaterialTheme.typography.bodyMedium, maxLines = 5, textDecoration = textDecoration)
            }
            
            if (note.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                TagPillsRow(tags = note.tags, maxVisible = 4)
            }

            Spacer(modifier = Modifier.height(8.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                category?.let {
                    CategoryBadgePill(
                        name = it.name,
                        colorHex = it.color,
                        iconKey = it.icon
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    note.dateTime?.let {
                        Text(text = "До: ${it.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(text = "Создано: ${note.createdAt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        }
    }
}
