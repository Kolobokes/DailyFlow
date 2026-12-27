package com.dailyflow.app.ui.screen

import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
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
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.ui.components.ActiveFilterPillData
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.CompactFilterBar
import com.dailyflow.app.ui.components.FilterSheetSection
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.SwipeableTaskCard
import com.dailyflow.app.ui.components.UnifiedFilterBottomSheet
import com.dailyflow.app.ui.components.UnifiedSearchField
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.viewmodel.OverdueViewModel
import com.dailyflow.app.ui.viewmodel.RecurringActionDialogState
import com.dailyflow.app.ui.viewmodel.RecurringActionType
import com.dailyflow.app.util.FilterStateHelper
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun OverdueScreen(
    navController: NavController,
    viewModel: OverdueViewModel = hiltViewModel()
) {
    val groupedTasks by viewModel.groupedOverdueTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val filterDate by viewModel.filterDate.collectAsState()
    val selectedCategoryIds by viewModel.selectedCategoryIds.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val activeTaskCategories = remember(categories) { categories.filter { !it.isArchived && it.forTasks } }
    val totalOverdueCount = remember(groupedTasks) { groupedTasks.values.sumOf { it.size } }
    val activeFilterCount = remember(filterDate, selectedCategoryIds, selectedTag) {
        FilterStateHelper.countActiveOverdueFilters(
            date = filterDate,
            selectedCategoryCount = selectedCategoryIds.size,
            selectedTag = selectedTag
        )
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var recurringDialogState by remember { mutableStateOf<RecurringActionDialogState?>(null) }
    val datePickerState = rememberDatePickerState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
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

    fun showPostponeSnackbar(message: String, previousTask: Task) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = context.getString(R.string.voice_cmd_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreTask(previousTask)
            }
        }
    }

    val activePills = buildList {
        filterDate?.let { date ->
            add(
                ActiveFilterPillData(
                    key = "overdue_date",
                    label = date.format(shortDateFormatter),
                    onRemove = { viewModel.setFilterDate(null) }
                )
            )
        }
        selectedCategoryIds.forEach { catId ->
            val cat = categories.find { it.id == catId }
            if (cat != null) {
                val catContent = CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                val catContainer = CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                add(
                    ActiveFilterPillData(
                        key = "overdue_cat_${cat.id}",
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
        if (!selectedTag.isNullOrBlank()) {
            add(
                ActiveFilterPillData(
                    key = "overdue_tag_$selectedTag",
                    label = "#$selectedTag",
                    onRemove = { viewModel.clearTagFilter() }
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
                        text = stringResource(R.string.overdue_screen_title),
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
                    if (groupedTasks.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.moveAllOverdueToToday { moved ->
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.overdue_moved_all_today_snackbar, moved.size),
                                            actionLabel = context.getString(R.string.voice_cmd_undo),
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.restoreTasks(moved)
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.overdue_move_all_today),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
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
                activePills = activePills
            )

            if (groupedTasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = if (activeFilterCount > 0 || searchQuery.isNotBlank()) {
                                stringResource(R.string.tasks_empty_filtered)
                            } else {
                                stringResource(R.string.overdue_screen_empty)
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
                ) {
                    groupedTasks.forEach { (date, tasks) ->
                        stickyHeader(key = date.toString()) {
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
                        items(
                            items = tasks,
                            key = { it.id }
                        ) { task ->
                            SwipeableTaskCard(
                                task = task,
                                category = categories.find { cat -> cat.id == task.categoryId },
                                onClick = { navController.navigate(Screen.TaskDetail.createRoute(task.id)) },
                                onToggle = { isCompleted -> viewModel.toggleTaskCompletion(task.id, isCompleted) },
                                onDelete = { viewModel.deleteTask(task.id) },
                                onCancel = { viewModel.cancelTask(task.id) },
                                onFocusClick = { navController.navigate(Screen.Focus.createRoute(task.id)) },
                                onPostponeToday = {
                                    viewModel.moveTaskToToday(task)
                                    showPostponeSnackbar(
                                        context.getString(R.string.task_postponed_today_snackbar, task.title),
                                        task
                                    )
                                },
                                onPostponeTomorrow = {
                                    viewModel.moveTaskToTomorrow(task)
                                    showPostponeSnackbar(
                                        context.getString(R.string.task_postponed_tomorrow_snackbar, task.title),
                                        task
                                    )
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
            resultCountText = stringResource(R.string.filters_show_results, totalOverdueCount),
            onReset = { viewModel.resetAllFilters() },
            onDismiss = { showFilterSheet = false }
        ) {
            FilterSheetSection(
                title = stringResource(R.string.filters_section_period),
                icon = Icons.Default.CalendarMonth
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterDate == null,
                        onClick = { viewModel.setFilterDate(null) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(stringResource(R.string.filters_date_all)) }
                    )
                    FilterChip(
                        selected = filterDate != null,
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                filterDate?.format(shortDateFormatter) ?: stringResource(R.string.filters_date_pick)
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
                    if (isDelete) stringResource(R.string.overdue_delete_recurring_title)
                    else stringResource(R.string.overdue_cancel_recurring_title)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.overdue_apply_changes_title))
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS)
                    }) {
                        Text(stringResource(R.string.overdue_apply_this))
                    }
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.THIS_AND_FUTURE)
                    }) {
                        Text(stringResource(R.string.overdue_apply_future))
                    }
                    TextButton(onClick = {
                        showRecurringDialog = false
                        viewModel.onRecurringActionScopeSelected(RecurrenceScope.ENTIRE_SERIES)
                    }) {
                        Text(stringResource(R.string.overdue_apply_series))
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
