package com.dailyflow.app.ui.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.RecurrenceScope
import androidx.compose.foundation.shape.RoundedCornerShape
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.SwipeableTaskCard
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.viewmodel.TasksViewModel
import com.dailyflow.app.ui.viewmodel.RecurringActionDialogState
import com.dailyflow.app.ui.viewmodel.RecurringActionType
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import android.content.res.Configuration
import java.util.Locale
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TasksScreen(
    navController: NavController,
    viewModel: TasksViewModel = hiltViewModel()
) {
    val groupedTasks by viewModel.groupedTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val filterDate by viewModel.filterDate.collectAsState()
    val statusFilter by viewModel.statusFilter.collectAsState()
    val selectedCategoryIds by viewModel.selectedCategoryIds.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val activeTaskCategories = remember(categories) { categories.filter { !it.isArchived && it.forTasks } }
    
    var showDatePicker by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var recurringDialogState by remember { mutableStateOf<RecurringActionDialogState?>(null) }
    val datePickerState = rememberDatePickerState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val currentLocale = remember(context) { 
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }
    
    val localizedContext = remember(context, currentLocale) {
        val config = Configuration(context.resources.configuration)
        config.setLocale(currentLocale)
        context.createConfigurationContext(config)
    }
    val localizedConfiguration = remember(localizedContext) { localizedContext.resources.configuration }

    LaunchedEffect(Unit) {
        viewModel.recurringActionDialog.collectLatest { state ->
            recurringDialogState = state
            showRecurringDialog = true
        }
    }

    LaunchedEffect(groupedTasks) {
        val today = LocalDate.now()
        val todayIndex = groupedTasks.keys.indexOf(today)
        if (todayIndex != -1) {
            coroutineScope.launch {
                // Calculate the exact index to scroll to
                val scrollIndex = groupedTasks.keys.take(todayIndex).sumOf { groupedTasks[it]?.size ?: 0 } + todayIndex
                listState.animateScrollToItem(index = scrollIndex)
            }
        }
    }

    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background

    Scaffold(
        containerColor = scaffoldBg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.all_tasks)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scaffoldBg),
                actions = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = stringResource(R.string.overdue_filter_tooltip))
                    }
                    if (filterDate != null) {
                        IconButton(onClick = { viewModel.setFilterDate(null) }) {
                            Icon(Icons.Default.FilterListOff, contentDescription = stringResource(R.string.overdue_filter_reset_tooltip))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .padding(horizontal = 16.dp)
        ) {
            if (showDatePicker) {
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            datePickerState.selectedDateMillis?.let {
                                val selectedDate = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                                viewModel.setFilterDate(selectedDate)
                            }
                            showDatePicker = false
                        }) {
                            Text(stringResource(R.string.ok))
                        }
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
            
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item { FilterChip(selected = statusFilter == TasksViewModel.StatusFilter.ALL, onClick = { viewModel.setStatusFilter(TasksViewModel.StatusFilter.ALL) }, label = { Text(stringResource(R.string.filter_all)) }) }
                item { FilterChip(selected = statusFilter == TasksViewModel.StatusFilter.OVERDUE, onClick = { viewModel.setStatusFilter(TasksViewModel.StatusFilter.OVERDUE) }, label = { Text(stringResource(R.string.filter_overdue)) }) }
                item { FilterChip(selected = statusFilter == TasksViewModel.StatusFilter.COMPLETED, onClick = { viewModel.setStatusFilter(TasksViewModel.StatusFilter.COMPLETED) }, label = { Text(stringResource(R.string.filter_completed)) }) }
                item { FilterChip(selected = statusFilter == TasksViewModel.StatusFilter.CANCELLED, onClick = { viewModel.setStatusFilter(TasksViewModel.StatusFilter.CANCELLED) }, label = { Text(stringResource(R.string.filter_cancelled)) }) }
            }

            // Multi-select Category Filter Row
            if (activeTaskCategories.isNotEmpty()) {
                val darkTheme = isAppInDarkTheme()
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedCategoryIds.isNotEmpty()) {
                        item(key = "reset_cats") {
                            AssistChip(
                                onClick = { viewModel.clearCategoryFilter() },
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(stringResource(R.string.day_lens_reset)) }
                            )
                        }
                    }
                    items(activeTaskCategories, key = { it.id }) { cat ->
                        val isSelected = cat.id in selectedCategoryIds
                        val contentColor = remember(cat.color, darkTheme) {
                            CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                        }
                        val containerColor = remember(cat.color, darkTheme) {
                            CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.toggleCategoryFilter(cat.id) },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                CategoryIcon(
                                    iconKey = cat.icon,
                                    tint = contentColor,
                                    size = 15.dp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = containerColor,
                                selectedLabelColor = contentColor
                            ),
                            label = { Text(cat.name, maxLines = 1) }
                        )
                    }
                    item(key = TasksViewModel.UNCATEGORIZED_ID) {
                        FilterChip(
                            selected = TasksViewModel.UNCATEGORIZED_ID in selectedCategoryIds,
                            onClick = { viewModel.toggleCategoryFilter(TasksViewModel.UNCATEGORIZED_ID) },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.filter_uncategorized)) }
                        )
                    }
                }
            }

            // #Tags Filter Row
            if (availableTags.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(availableTags, key = { "tag_${it.lowercase()}" }) { tag ->
                        FilterChip(
                            selected = selectedTag.equals(tag, ignoreCase = true),
                            onClick = { viewModel.toggleTagFilter(tag) },
                            shape = RoundedCornerShape(10.dp),
                            label = { Text("#$tag", maxLines = 1) }
                        )
                    }
                }
            }

            if (groupedTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.no_tasks))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupedTasks.forEach { (date, tasks) ->
                        stickyHeader {
                            Row(
                                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = date.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", currentLocale)),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(tasks, key = { it.id }) { task ->
                            SwipeableTaskCard(
                                task = task,
                                category = categories.find { cat -> cat.id == task.categoryId },
                                onClick = { navController.navigate(Screen.TaskDetail.createRoute(task.id)) },
                                onToggle = { isCompleted -> viewModel.toggleTaskCompletion(task.id, isCompleted) },
                                onDelete = { viewModel.deleteTask(task.id) },
                                onCancel = { viewModel.cancelTask(task.id) },
                                onFocusClick = { navController.navigate(Screen.Focus.createRoute(task.id)) },
                                onPostponeTomorrow = {
                                    viewModel.rescheduleTaskToTomorrow(task)
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.task_postponed_tomorrow_snackbar, task.title),
                                            actionLabel = context.getString(R.string.voice_cmd_undo),
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.restoreTask(task)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRecurringDialog && recurringDialogState != null) {
        val state = recurringDialogState!!
        val isDelete = state.actionType == RecurringActionType.DELETE
        AlertDialog(
            onDismissRequest = {
                showRecurringDialog = false
                viewModel.dismissRecurringActionDialog()
            },
            title = { Text(if (isDelete) stringResource(R.string.recurring_action_delete_title) else stringResource(R.string.recurring_action_cancel_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.recurring_action_message))
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS)
                    }) {
                        Text(stringResource(R.string.recurring_action_this))
                    }
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS_AND_FUTURE)
                    }) {
                        Text(stringResource(R.string.recurring_action_future))
                    }
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.ENTIRE_SERIES)
                    }) {
                        Text(stringResource(R.string.recurring_action_series))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showRecurringDialog = false
                    viewModel.dismissRecurringActionDialog()
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
