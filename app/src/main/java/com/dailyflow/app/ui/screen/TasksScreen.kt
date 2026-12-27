package com.dailyflow.app.ui.screen

import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.RecurrenceScope
import com.dailyflow.app.ui.components.ActiveFilterPillData
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.CompactFilterBar
import com.dailyflow.app.ui.components.FilterSheetSection
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.QuickFilterChipData
import com.dailyflow.app.ui.components.SwipeableTaskCard
import com.dailyflow.app.ui.components.UnifiedFilterBottomSheet
import com.dailyflow.app.ui.components.UnifiedSearchField
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.viewmodel.RecurringActionDialogState
import com.dailyflow.app.ui.viewmodel.RecurringActionType
import com.dailyflow.app.ui.viewmodel.TasksViewModel
import com.dailyflow.app.util.FilterStateHelper
import com.dailyflow.app.util.TaskDatePreset
import com.dailyflow.app.util.TaskSortOrder
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    navController: NavController,
    viewModel: TasksViewModel = hiltViewModel()
) {
    val groupedTasks by viewModel.groupedTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val filterDate by viewModel.filterDate.collectAsState()
    val datePreset by viewModel.datePreset.collectAsState()
    val statusFilter by viewModel.statusFilter.collectAsState()
    val selectedCategoryIds by viewModel.selectedCategoryIds.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()

    val activeTaskCategories = remember(categories) { categories.filter { !it.isArchived && it.forTasks } }
    val totalTaskCount = remember(groupedTasks) { groupedTasks.values.sumOf { it.size } }

    val activeFilterCount = remember(statusFilter, datePreset, selectedCategoryIds, selectedTag, sortOrder) {
        FilterStateHelper.countActiveTaskFilters(
            isStatusNonDefault = statusFilter != TasksViewModel.StatusFilter.ALL,
            datePreset = datePreset,
            selectedCategoryCount = selectedCategoryIds.size,
            selectedTag = selectedTag,
            sortOrder = sortOrder
        )
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var recurringDialogState by remember { mutableStateOf<RecurringActionDialogState?>(null) }

    val datePickerState = rememberDatePickerState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val darkTheme = isAppInDarkTheme()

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
    val shortDateFormatter = remember(currentLocale) { DateTimeFormatter.ofPattern("d MMM", currentLocale) }

    LaunchedEffect(Unit) {
        viewModel.recurringActionDialog.collectLatest { state ->
            recurringDialogState = state
            showRecurringDialog = true
        }
    }

    var didInitialScroll by remember { mutableStateOf(false) }
    LaunchedEffect(groupedTasks) {
        if (!didInitialScroll && groupedTasks.isNotEmpty()) {
            val today = LocalDate.now()
            val todayIndex = groupedTasks.keys.indexOf(today)
            if (todayIndex != -1) {
                val scrollIndex = groupedTasks.keys.take(todayIndex).sumOf { groupedTasks[it]?.size ?: 0 } + todayIndex
                listState.scrollToItem(index = scrollIndex)
            }
            didInitialScroll = true
        }
    }

    val quickChips = listOf(
        QuickFilterChipData(
            key = "all",
            label = stringResource(R.string.filter_all),
            selected = statusFilter == TasksViewModel.StatusFilter.ALL,
            onClick = { viewModel.setStatusFilter(TasksViewModel.StatusFilter.ALL) }
        ),
        QuickFilterChipData(
            key = "active",
            label = stringResource(R.string.filter_active),
            selected = statusFilter == TasksViewModel.StatusFilter.ACTIVE,
            onClick = { viewModel.toggleStatusFilter(TasksViewModel.StatusFilter.ACTIVE) }
        ),
        QuickFilterChipData(
            key = "overdue",
            label = stringResource(R.string.filter_overdue),
            selected = statusFilter == TasksViewModel.StatusFilter.OVERDUE,
            onClick = { viewModel.toggleStatusFilter(TasksViewModel.StatusFilter.OVERDUE) }
        ),
        QuickFilterChipData(
            key = "completed",
            label = stringResource(R.string.filter_completed),
            selected = statusFilter == TasksViewModel.StatusFilter.COMPLETED,
            onClick = { viewModel.toggleStatusFilter(TasksViewModel.StatusFilter.COMPLETED) }
        ),
        QuickFilterChipData(
            key = "cancelled",
            label = stringResource(R.string.filter_cancelled),
            selected = statusFilter == TasksViewModel.StatusFilter.CANCELLED,
            onClick = { viewModel.toggleStatusFilter(TasksViewModel.StatusFilter.CANCELLED) }
        )
    )

    val activePills = buildList {
        if (datePreset != TaskDatePreset.ALL) {
            val dateLabel = when (datePreset) {
                TaskDatePreset.TODAY -> stringResource(R.string.quick_add_today)
                TaskDatePreset.TOMORROW -> stringResource(R.string.quick_add_tomorrow)
                TaskDatePreset.THIS_WEEK -> stringResource(R.string.filters_date_week)
                TaskDatePreset.CUSTOM -> filterDate?.format(shortDateFormatter) ?: stringResource(R.string.filters_date_pick)
                TaskDatePreset.ALL -> ""
            }
            add(
                ActiveFilterPillData(
                    key = "date_preset",
                    label = dateLabel,
                    onRemove = { viewModel.setDatePreset(TaskDatePreset.ALL) }
                )
            )
        }
        selectedCategoryIds.forEach { catId ->
            if (catId == TasksViewModel.UNCATEGORIZED_ID) {
                add(
                    ActiveFilterPillData(
                        key = "cat_uncat",
                        label = stringResource(R.string.filter_uncategorized),
                        onRemove = { viewModel.toggleCategoryFilter(catId) }
                    )
                )
            } else {
                val cat = categories.find { it.id == catId }
                if (cat != null) {
                    val catContent = CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                    val catContainer = CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                    add(
                        ActiveFilterPillData(
                            key = "cat_${cat.id}",
                            label = cat.name,
                            containerColor = catContainer,
                            contentColor = catContent,
                            leadingContent = {
                                CategoryIcon(iconKey = cat.icon, tint = catContent, size = 14.dp)
                            },
                            onRemove = { viewModel.toggleCategoryFilter(cat.id) }
                        )
                    )
                }
            }
        }
        if (!selectedTag.isNullOrBlank()) {
            add(
                ActiveFilterPillData(
                    key = "tag_$selectedTag",
                    label = "#$selectedTag",
                    onRemove = { viewModel.clearTagFilter() }
                )
            )
        }
        if (sortOrder == TaskSortOrder.BY_PRIORITY) {
            add(
                ActiveFilterPillData(
                    key = "sort_priority",
                    label = stringResource(R.string.filters_sort_by_priority),
                    onRemove = { viewModel.setSortOrder(TaskSortOrder.BY_DATE) }
                )
            )
        }
    }

    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background

    Scaffold(
        containerColor = scaffoldBg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.all_tasks),
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scaffoldBg),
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
                            contentDescription = stringResource(R.string.tasks_search_hint),
                            tint = if (showSearchBar || searchQuery.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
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
            UnifiedSearchField(
                visible = showSearchBar,
                query = searchQuery,
                placeholder = stringResource(R.string.tasks_search_hint),
                onQueryChange = { viewModel.updateSearchQuery(it) }
            )

            CompactFilterBar(
                activeFilterCount = activeFilterCount,
                onOpenFilters = { showFilterSheet = true },
                onResetAll = { viewModel.resetAllFilters() },
                quickChips = quickChips,
                activePills = activePills
            )

            if (groupedTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = if (searchQuery.isNotBlank() || activeFilterCount > 0) {
                                Icons.Default.SearchOff
                            } else {
                                Icons.Default.CheckCircleOutline
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (searchQuery.isNotBlank() || activeFilterCount > 0) {
                                stringResource(R.string.tasks_empty_filtered)
                            } else {
                                stringResource(R.string.no_tasks)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeFilterCount > 0 || searchQuery.isNotBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.resetAllFilters()
                                    viewModel.updateSearchQuery("")
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(stringResource(R.string.day_lens_reset))
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
                ) {
                    groupedTasks.forEach { (date, tasks) ->
                        stickyHeader(key = "header_$date") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", currentLocale)),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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

    if (showFilterSheet) {
        UnifiedFilterBottomSheet(
            title = stringResource(R.string.filters_sheet_title),
            activeFilterCount = activeFilterCount,
            resultCountText = stringResource(R.string.filters_show_results, totalTaskCount),
            onReset = { viewModel.resetAllFilters() },
            onDismiss = { showFilterSheet = false }
        ) {
            FilterSheetSection(
                title = stringResource(R.string.filters_section_status),
                icon = Icons.Default.Flag
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TasksViewModel.StatusFilter.ALL to stringResource(R.string.filter_all),
                        TasksViewModel.StatusFilter.ACTIVE to stringResource(R.string.filter_active),
                        TasksViewModel.StatusFilter.OVERDUE to stringResource(R.string.filter_overdue),
                        TasksViewModel.StatusFilter.COMPLETED to stringResource(R.string.filter_completed),
                        TasksViewModel.StatusFilter.CANCELLED to stringResource(R.string.filter_cancelled)
                    ).forEach { (status, label) ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { viewModel.setStatusFilter(status) },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(label) }
                        )
                    }
                }
            }

            FilterSheetSection(
                title = stringResource(R.string.filters_section_period),
                icon = Icons.Default.CalendarMonth
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = datePreset == TaskDatePreset.ALL,
                        onClick = { viewModel.setDatePreset(TaskDatePreset.ALL) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filters_date_all)) }
                    )
                    FilterChip(
                        selected = datePreset == TaskDatePreset.TODAY,
                        onClick = { viewModel.setDatePreset(TaskDatePreset.TODAY) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.quick_add_today)) }
                    )
                    FilterChip(
                        selected = datePreset == TaskDatePreset.TOMORROW,
                        onClick = { viewModel.setDatePreset(TaskDatePreset.TOMORROW) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.quick_add_tomorrow)) }
                    )
                    FilterChip(
                        selected = datePreset == TaskDatePreset.THIS_WEEK,
                        onClick = { viewModel.setDatePreset(TaskDatePreset.THIS_WEEK) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filters_date_week)) }
                    )
                    FilterChip(
                        selected = datePreset == TaskDatePreset.CUSTOM,
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (datePreset == TaskDatePreset.CUSTOM && filterDate != null) {
                                    filterDate!!.format(shortDateFormatter)
                                } else {
                                    stringResource(R.string.filters_date_pick)
                                }
                            )
                        }
                    )
                }
            }

            if (activeTaskCategories.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_categories),
                    icon = Icons.AutoMirrored.Filled.Label
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeTaskCategories.forEach { cat ->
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
                                    CategoryIcon(iconKey = cat.icon, tint = contentColor, size = 15.dp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = containerColor,
                                    selectedLabelColor = contentColor
                                ),
                                label = { Text(cat.name, maxLines = 1) }
                            )
                        }
                        FilterChip(
                            selected = TasksViewModel.UNCATEGORIZED_ID in selectedCategoryIds,
                            onClick = { viewModel.toggleCategoryFilter(TasksViewModel.UNCATEGORIZED_ID) },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(stringResource(R.string.filter_uncategorized)) }
                        )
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
                                onClick = { viewModel.toggleTagFilter(tag) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text("#$tag", maxLines = 1) }
                            )
                        }
                    }
                }
            }

            FilterSheetSection(
                title = stringResource(R.string.filters_section_sort),
                icon = Icons.AutoMirrored.Filled.Sort
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sortOrder == TaskSortOrder.BY_DATE,
                        onClick = { viewModel.setSortOrder(TaskSortOrder.BY_DATE) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filters_sort_by_date)) }
                    )
                    FilterChip(
                        selected = sortOrder == TaskSortOrder.BY_PRIORITY,
                        onClick = { viewModel.setSortOrder(TaskSortOrder.BY_PRIORITY) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filters_sort_by_priority)) }
                    )
                }
            }
        }
    }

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
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration
            ) {
                DatePicker(state = datePickerState)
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
            title = {
                Text(
                    if (isDelete) stringResource(R.string.recurring_action_delete_title)
                    else stringResource(R.string.recurring_action_cancel_title)
                )
            },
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
