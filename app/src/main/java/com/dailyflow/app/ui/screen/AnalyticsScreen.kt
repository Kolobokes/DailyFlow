package com.dailyflow.app.ui.screen

import android.graphics.Color.parseColor
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.ui.components.ActiveFilterPillData
import com.dailyflow.app.ui.components.CategoryAvatar
import com.dailyflow.app.ui.components.CategoryIcon
import com.dailyflow.app.ui.components.CompactFilterBar
import com.dailyflow.app.ui.components.FilterSheetSection
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.components.QuickFilterChipData
import com.dailyflow.app.ui.components.UnifiedFilterBottomSheet
import com.dailyflow.app.ui.components.isAppInDarkTheme
import com.dailyflow.app.ui.navigation.Screen
import com.dailyflow.app.ui.theme.CategoryColorPalette
import com.dailyflow.app.ui.theme.CompletedColor
import com.dailyflow.app.ui.theme.TabularTimeTextStyle
import com.dailyflow.app.ui.viewmodel.AnalyticsPeriodPreset
import com.dailyflow.app.ui.viewmodel.AnalyticsUiState
import com.dailyflow.app.ui.viewmodel.AnalyticsViewModel
import com.dailyflow.app.ui.viewmodel.CategoryDistribution
import com.dailyflow.app.ui.viewmodel.CompletionStats
import com.dailyflow.app.ui.viewmodel.OverdueTaskItem
import com.dailyflow.app.ui.viewmodel.WorkloadHeatmapCell
import com.dailyflow.app.util.CategoryBalanceAnalytics
import com.dailyflow.app.util.CategoryTimeSlice
import com.dailyflow.app.util.FilterStateHelper
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    navController: NavController,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val darkTheme = isAppInDarkTheme()

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }
    val isRussian = remember(locale) { locale.language.equals("ru", ignoreCase = true) }

    val showStartPicker = remember { mutableStateOf(false) }
    val showEndPicker = remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var drillDownSlice by remember { mutableStateOf<CategoryTimeSlice?>(null) }

    val activeFilterCount = remember(uiState.selectedPreset, uiState.selectedCategoryIds) {
        FilterStateHelper.countActiveAnalyticsFilters(
            isPeriodNonDefault = uiState.selectedPreset != AnalyticsPeriodPreset.TODAY,
            selectedCategoryCount = uiState.selectedCategoryIds.size
        )
    }

    val quickPeriodChips = listOf(
        QuickFilterChipData(
            key = "today",
            label = stringResource(R.string.analytics_period_today),
            selected = uiState.selectedPreset == AnalyticsPeriodPreset.TODAY,
            onClick = { viewModel.selectPreset(AnalyticsPeriodPreset.TODAY) }
        ),
        QuickFilterChipData(
            key = "week",
            label = stringResource(R.string.analytics_period_week),
            selected = uiState.selectedPreset == AnalyticsPeriodPreset.WEEK,
            onClick = { viewModel.selectPreset(AnalyticsPeriodPreset.WEEK) }
        ),
        QuickFilterChipData(
            key = "month",
            label = stringResource(R.string.analytics_period_month),
            selected = uiState.selectedPreset == AnalyticsPeriodPreset.MONTH,
            onClick = { viewModel.selectPreset(AnalyticsPeriodPreset.MONTH) }
        )
    )

    val activePills = buildList {
        if (uiState.selectedPreset in listOf(
                AnalyticsPeriodPreset.QUARTER,
                AnalyticsPeriodPreset.YEAR,
                AnalyticsPeriodPreset.CUSTOM
            )
        ) {
            val periodLabel = when (uiState.selectedPreset) {
                AnalyticsPeriodPreset.QUARTER -> stringResource(R.string.analytics_period_quarter)
                AnalyticsPeriodPreset.YEAR -> stringResource(R.string.analytics_period_year)
                AnalyticsPeriodPreset.CUSTOM -> "${uiState.startDate.formatForDisplay()} — ${uiState.endDate.formatForDisplay()}"
                else -> ""
            }
            add(
                ActiveFilterPillData(
                    key = "analytics_period",
                    label = periodLabel,
                    onRemove = { viewModel.selectPreset(AnalyticsPeriodPreset.TODAY) }
                )
            )
        }
        uiState.selectedCategoryIds.forEach { catId ->
            val cat = uiState.availableCategories.find { it.id == catId }
            if (cat != null) {
                val catContent = CategoryColorPalette.adaptiveContentColor(cat.color, darkTheme)
                val catContainer = CategoryColorPalette.adaptiveContainerColor(cat.color, darkTheme)
                add(
                    ActiveFilterPillData(
                        key = "analytics_cat_${cat.id}",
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

    val hasBg = LocalHasActiveBackground.current
    val scaffoldBg = if (hasBg) Color.Transparent else MaterialTheme.colorScheme.background

    Scaffold(
        containerColor = scaffoldBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.analytics_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = scaffoldBg
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CompactFilterBar(
                activeFilterCount = activeFilterCount,
                onOpenFilters = { showFilterSheet = true },
                onResetAll = { viewModel.resetFilters() },
                quickChips = quickPeriodChips,
                activePills = activePills
            )

            if (uiState.selectedPreset == AnalyticsPeriodPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showStartPicker.value = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${stringResource(R.string.analytics_start_date)}: ${uiState.startDate.formatForDisplay()}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showEndPicker.value = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${stringResource(R.string.analytics_end_date)}: ${uiState.endDate.formatForDisplay()}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.analytics_selected_period,
                        uiState.startDate.formatForDisplay(),
                        uiState.endDate.formatForDisplay()
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CompletionReportCard(stats = uiState.completionStats)

            CategoryReportCard(
                uiState = uiState,
                isRussian = isRussian,
                onCategoryClick = { slice -> drillDownSlice = slice }
            )

            WorkloadReportCard(uiState = uiState)

            OverdueReportCard(
                uiState = uiState,
                onViewAll = { navController.navigate(Screen.OverdueTasks.route) }
            )
        }
    }

    if (showFilterSheet) {
        UnifiedFilterBottomSheet(
            title = stringResource(R.string.filters_sheet_title),
            activeFilterCount = activeFilterCount,
            resultCountText = stringResource(R.string.filters_show_results, uiState.totalTasks),
            onReset = { viewModel.resetFilters() },
            onDismiss = { showFilterSheet = false }
        ) {
            FilterSheetSection(
                title = stringResource(R.string.analytics_period_label),
                icon = Icons.Default.CalendarMonth
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnalyticsPeriodPreset.values().forEach { preset ->
                        FilterChip(
                            selected = uiState.selectedPreset == preset,
                            onClick = { viewModel.selectPreset(preset) },
                            shape = RoundedCornerShape(12.dp),
                            label = {
                                Text(
                                    text = stringResource(
                                        when (preset) {
                                            AnalyticsPeriodPreset.TODAY -> R.string.analytics_period_today
                                            AnalyticsPeriodPreset.WEEK -> R.string.analytics_period_week
                                            AnalyticsPeriodPreset.MONTH -> R.string.analytics_period_month
                                            AnalyticsPeriodPreset.QUARTER -> R.string.analytics_period_quarter
                                            AnalyticsPeriodPreset.YEAR -> R.string.analytics_period_year
                                            AnalyticsPeriodPreset.CUSTOM -> R.string.analytics_period_custom
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
                if (uiState.selectedPreset == AnalyticsPeriodPreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { showStartPicker.value = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${stringResource(R.string.analytics_start_date)}: ${uiState.startDate.formatForDisplay()}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = { showEndPicker.value = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${stringResource(R.string.analytics_end_date)}: ${uiState.endDate.formatForDisplay()}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (uiState.availableCategories.isNotEmpty()) {
                FilterSheetSection(
                    title = stringResource(R.string.filters_section_categories),
                    icon = Icons.AutoMirrored.Filled.Label
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.availableCategories.forEach { cat ->
                            val isSelected = cat.id in uiState.selectedCategoryIds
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
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = containerColor,
                                    selectedLabelColor = contentColor
                                ),
                                label = { Text(cat.name, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStartPicker.value) {
        val startPickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = uiState.startDate.toEpochMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker.value = false },
            confirmButton = {
                TextButton(onClick = {
                    startPickerState.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        viewModel.updateCustomStart(date)
                    }
                    showStartPicker.value = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker.value = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            val russianContext = remember(context) {
                val config = android.content.res.Configuration(configuration)
                config.setLocale(locale)
                context.createConfigurationContext(config)
            }
            val russianConfiguration = remember(russianContext) { russianContext.resources.configuration }
            androidx.compose.runtime.CompositionLocalProvider(
                LocalContext provides russianContext,
                LocalConfiguration provides russianConfiguration
            ) {
                androidx.compose.material3.DatePicker(state = startPickerState)
            }
        }
    }

    if (showEndPicker.value) {
        val endPickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = uiState.endDate.toEpochMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showEndPicker.value = false },
            confirmButton = {
                TextButton(onClick = {
                    endPickerState.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        viewModel.updateCustomEnd(date)
                    }
                    showEndPicker.value = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker.value = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            val russianContext = remember(context) {
                val config = android.content.res.Configuration(configuration)
                config.setLocale(locale)
                context.createConfigurationContext(config)
            }
            val russianConfiguration = remember(russianContext) { russianContext.resources.configuration }
            androidx.compose.runtime.CompositionLocalProvider(
                LocalContext provides russianContext,
                LocalConfiguration provides russianConfiguration
            ) {
                androidx.compose.material3.DatePicker(state = endPickerState)
            }
        }
    }

    drillDownSlice?.let { slice ->
        val categoryTasks = remember(uiState.tasksInRange, slice.categoryId) {
            uiState.tasksInRange
                .filter { it.status != TaskStatus.CANCELLED && it.categoryId == slice.categoryId }
                .sortedByDescending { it.startDateTime ?: it.createdAt }
        }
        CategoryTasksDrillDownSheet(
            slice = slice,
            tasks = categoryTasks,
            isRussian = isRussian,
            onDismiss = { drillDownSlice = null },
            onTaskClick = { taskId ->
                drillDownSlice = null
                navController.navigate(Screen.TaskDetail.createRoute(taskId))
            }
        )
    }
}

@Composable
private fun CompletionReportCard(stats: CompletionStats?) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.analytics_completion_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (stats == null) {
                Text(
                    text = stringResource(R.string.analytics_completion_no_tasks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.analytics_completion_for_period, stats.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val percent = stats.completionPercent.coerceIn(0f, 100f)
                val progress = percent / 100f

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.analytics_completion_planned, stats.planned),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.analytics_completion_completed,
                                stats.completed
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Text(
                        text = stringResource(
                            R.string.analytics_completion_percentage,
                            percent.roundToInt()
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryReportCard(
    uiState: AnalyticsUiState,
    isRussian: Boolean,
    onCategoryClick: (CategoryTimeSlice) -> Unit
) {
    var modeIndex by remember { mutableStateOf(1) } // 0 = By tasks, 1 = By time
    val balance = uiState.categoryBalance
    val isDark = isAppInDarkTheme()
    val fallbackColor = MaterialTheme.colorScheme.primary

    val orderedSlices = remember(balance.slices, modeIndex) {
        if (modeIndex == 1) {
            balance.slices.sortedByDescending { it.plannedMinutes }
        } else {
            balance.slices.sortedByDescending { it.count }
        }
    }

    Card(shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.analytics_category_report_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text(stringResource(R.string.analytics_mode_tasks)) }
                )
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text(stringResource(R.string.analytics_mode_time)) }
                )
            }

            if (orderedSlices.isEmpty()) {
                Text(
                    text = stringResource(R.string.analytics_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = if (modeIndex == 1) {
                        stringResource(
                            R.string.analytics_time_summary,
                            CategoryBalanceAnalytics.formatDuration(balance.totalPlannedMinutes, isRussian),
                            CategoryBalanceAnalytics.formatDuration(balance.totalCompletedMinutes, isRussian)
                        )
                    } else {
                        stringResource(R.string.analytics_total_tasks, balance.totalTasks)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                // Segmented Life-Balance Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    orderedSlices.forEach { slice ->
                        val weightVal = if (modeIndex == 1) slice.percentByTime else slice.percentByCount
                        if (weightVal > 0.5f) {
                            val segColor = CategoryColorPalette.parseColor(slice.color, fallbackColor)
                            Box(
                                modifier = Modifier
                                    .weight(weightVal)
                                    .fillMaxSize()
                                    .background(segColor)
                            )
                        }
                    }
                }

                // Detailed interactive rows
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    orderedSlices.forEach { slice ->
                        val displayName = if (slice.categoryId == null) {
                            stringResource(R.string.analytics_uncategorized)
                        } else {
                            slice.name
                        }
                        val percent = if (modeIndex == 1) slice.percentByTime else slice.percentByCount
                        val progress = (percent / 100f).coerceIn(0f, 1f)
                        val barColor = CategoryColorPalette.parseColor(slice.color, fallbackColor)
                        val readableAccent = CategoryColorPalette.adaptiveContentColor(barColor, isDark)
                        val plannedText = CategoryBalanceAnalytics.formatDuration(slice.plannedMinutes, isRussian)
                        val completedText = CategoryBalanceAnalytics.formatDuration(slice.completedMinutes, isRussian)

                        Surface(
                            onClick = { onCategoryClick(slice) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CategoryAvatar(
                                        colorHex = slice.color,
                                        iconKey = slice.icon,
                                        size = 32.dp,
                                        iconSize = 16.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (modeIndex == 1) {
                                                stringResource(
                                                    R.string.analytics_time_row_detail,
                                                    completedText,
                                                    plannedText,
                                                    slice.completedCount,
                                                    slice.count
                                                )
                                            } else {
                                                stringResource(
                                                    R.string.analytics_tasks_row_detail,
                                                    slice.completedCount,
                                                    slice.count,
                                                    plannedText
                                                )
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (modeIndex == 1) plannedText else "${slice.count}",
                                            style = TabularTimeTextStyle.copy(fontWeight = FontWeight.Bold),
                                            color = readableAccent
                                        )
                                        Text(
                                            text = String.format(Locale.getDefault(), "%.0f%%", percent),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.analytics_tap_category_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryTasksDrillDownSheet(
    slice: CategoryTimeSlice,
    tasks: List<Task>,
    isRussian: Boolean,
    onDismiss: () -> Unit,
    onTaskClick: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val displayName = if (slice.categoryId == null) {
        stringResource(R.string.analytics_uncategorized)
    } else {
        slice.name
    }
    val dateTimeFormatter = remember { DateTimeFormatter.ofPattern("dd.MM · HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryAvatar(
                    colorHex = slice.color,
                    iconKey = slice.icon,
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.analytics_category_tasks_title, displayName, tasks.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            R.string.analytics_time_summary,
                            CategoryBalanceAnalytics.formatDuration(slice.plannedMinutes, isRussian),
                            CategoryBalanceAnalytics.formatDuration(slice.completedMinutes, isRussian)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tasks, key = { it.id }) { task ->
                    val isDone = task.status == TaskStatus.COMPLETED
                    val timeLabel = task.startDateTime?.format(dateTimeFormatter).orEmpty()
                    Surface(
                        onClick = { onTaskClick(task.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isDone) CompletedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (timeLabel.isNotEmpty()) {
                                    Text(
                                        text = timeLabel,
                                        style = TabularTimeTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverdueReportCard(
    uiState: AnalyticsUiState,
    onViewAll: () -> Unit
) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.analytics_overdue_report_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.analytics_overdue_total, uiState.overdueTasks.size),
                style = MaterialTheme.typography.bodyMedium
            )

            if (uiState.overdueTasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.analytics_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (uiState.overdueDistribution.isNotEmpty()) {
                    CategoryDistributionChart(uiState.overdueDistribution)
                }
                OverdueTaskList(
                    tasks = uiState.overdueTasks.take(5)
                )
                if (uiState.overdueTasks.size > 5) {
                    TextButton(onClick = onViewAll) {
                        Text(text = stringResource(R.string.analytics_view_all_overdue))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionChart(items: List<CategoryDistribution>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { item ->
            val progress = (item.percent / 100f).coerceIn(0f, 1f)
            val fallbackColor = MaterialTheme.colorScheme.primary
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryAvatar(
                            colorHex = item.color,
                            iconKey = item.icon,
                            size = 24.dp,
                            iconSize = 13.dp
                        )
                        Text(
                            text = if (item.categoryId == null) stringResource(R.string.analytics_uncategorized) else item.name,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = String.format(Locale.getDefault(), "%.1f%%", item.percent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = parseCategoryColor(item.color, fallbackColor),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = stringResource(R.string.analytics_item_count, item.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverdueTaskList(tasks: List<OverdueTaskItem>) {
    val formatter = remember { DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tasks.forEach { task ->
            val fallbackColor = MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        task.categoryName?.let { name ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(parseCategoryColor(task.categoryColor, fallbackColor))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        val due = task.dueDate
                        Text(
                            text = due?.format(formatter)
                                ?: stringResource(R.string.analytics_overdue_no_due),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkloadReportCard(uiState: AnalyticsUiState) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.analytics_workload_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.analytics_workload_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.workloadHeatmap.isEmpty()) {
                Text(
                    text = stringResource(R.string.analytics_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                WorkloadHeatmap(uiState.workloadHeatmap)
            }
        }
    }
}

private fun parseCategoryColor(colorString: String?, fallback: Color): Color =
    colorString?.let { runCatching { Color(parseColor(it)) }.getOrNull() } ?: fallback

private fun LocalDate.toEpochMillis(): Long =
    this.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun LocalDate.formatForDisplay(): String {
    val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.getDefault())
    return this.format(formatter)
}

@Composable
private fun WorkloadHeatmap(cells: List<WorkloadHeatmapCell>) {
    val context = LocalContext.current
    val locale = remember(context) {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
    }
    val dayOrder = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY
    )
    val dayLabels = remember(locale) {
        dayOrder.map { day ->
            day.getDisplayName(TextStyle.SHORT, locale)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.analytics_workload_day),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.width(60.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.analytics_workload_task_count),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        dayOrder.forEachIndexed { index, day ->
            val cell = cells.find { it.dayOfWeek == day } ?: WorkloadHeatmapCell(day, 0, 0, 0f)
            val intensity = cell.intensity
            val color = if (intensity == 0f) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + 0.75f * intensity)
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = dayLabels[index],
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(60.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (intensity > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(intensity.coerceIn(0.001f, 1f), fill = true)
                                .height(24.dp)
                                .background(color, RoundedCornerShape(4.dp))
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(0.001f, fill = true))
                    }
                    Text(
                        text = "${cell.count}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.width(40.dp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}