package com.dailyflow.app.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dailyflow.app.R
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.screen.*
import kotlinx.coroutines.delay

data class BottomNavItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyFlowNavigation(
    initialTaskId: String? = null,
    openFocusOnLaunch: Boolean = false,
    openQuickAddOnLaunch: Boolean = false,
    openVoiceOnLaunch: Boolean = false,
    onLaunchIntentConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val textMeasurer = rememberTextMeasurer()
    val density = LocalContext.current.resources.displayMetrics.density

    // Обрабатываем переходы из уведомлений (Фокус или Напоминание о задаче) и виджетов
    LaunchedEffect(initialTaskId, openFocusOnLaunch, openQuickAddOnLaunch, openVoiceOnLaunch) {
        if (openFocusOnLaunch) {
            delay(200)
            navController.navigate(Screen.Focus.createRoute(initialTaskId)) {
                launchSingleTop = true
            }
            onLaunchIntentConsumed()
        } else if (openQuickAddOnLaunch || openVoiceOnLaunch) {
            navController.navigate(Screen.Home.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
            }
        } else if (!initialTaskId.isNullOrBlank()) {
            delay(250)
            navController.navigate(Screen.TaskDetail.createRoute(taskId = initialTaskId)) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
            }
            onLaunchIntentConsumed()
        }
    }

    val bottomNavItems = listOf(
        BottomNavItem(stringResource(R.string.nav_home), Icons.Default.AccessTime, Screen.Home.route),
        BottomNavItem(stringResource(R.string.nav_tasks), Icons.AutoMirrored.Filled.Assignment, Screen.Tasks.route),
        BottomNavItem(stringResource(R.string.nav_notes), Icons.AutoMirrored.Filled.Note, Screen.Notes.route),
        BottomNavItem(stringResource(R.string.nav_statistics), Icons.Default.BarChart, Screen.Analytics.route),
        BottomNavItem(stringResource(R.string.nav_settings), Icons.Default.Settings, Screen.Settings.route)
    )

    val currentRoute = currentDestination?.route?.substringBefore("?")
    val showBottomBar = currentRoute in bottomNavItems.map { it.route }

    val hasBg = LocalHasActiveBackground.current

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = if (hasBg) {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    tonalElevation = 0.dp
                ) {
                    val showLabels = bottomNavItems.all { item ->
                        val result = textMeasurer.measure(text = item.title, style = MaterialTheme.typography.labelMedium)
                        (result.size.width / density) <= 68f
                    }
                    bottomNavItems.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.title) },
                            label = { if (showLabels) Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = currentDestination?.hierarchy?.any { destination ->
                                destination.route?.substringBefore("?") == item.route
                            } == true,
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            onClick = {
                                val targetRoute = when (item.route) {
                                    Screen.Notes.route -> Screen.Notes.createRoute()
                                    else -> item.route
                                }
                                navController.navigate(targetRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .padding(bottom = innerPadding.calculateBottomPadding())
                .consumeWindowInsets(androidx.compose.foundation.layout.PaddingValues(bottom = innerPadding.calculateBottomPadding()))
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    navController = navController,
                    openQuickAddOnStart = openQuickAddOnLaunch,
                    openVoiceOnStart = openVoiceOnLaunch,
                    onQuickAddOpened = onLaunchIntentConsumed,
                    onVoiceOpened = onLaunchIntentConsumed
                )
            }
            composable(Screen.Tasks.route) {
                TasksScreen(navController = navController)
            }
            composable(
                route = "${Screen.Notes.route}?date={date}",
                arguments = listOf(navArgument("date") { type = NavType.StringType; nullable = true })
            ) {
                NotesScreen(navController = navController)
            }
            composable(Screen.Notes.route) {
                NotesScreen(navController = navController)
            }
            composable(Screen.CategoryManagement.route) {
                CategoryManagementScreen(navController = navController)
            }
            composable(Screen.OverdueTasks.route) {
                OverdueTasksScreen(navController = navController)
            }
            composable(Screen.NotificationSettings.route) {
                NotificationSettingsScreen(navController = navController)
            }
            composable(Screen.LanguageSelection.route) {
                LanguageSelectionScreen(navController = navController)
            }
            composable(Screen.CalendarSettings.route) {
                CalendarSettingsScreen(navController = navController)
            }
            composable(Screen.Analytics.route) {
                AnalyticsScreen(navController = navController)
            }
            composable(Screen.Settings.route) {
                SettingsScreen(navController = navController)
            }
            composable(
                route = Screen.TaskDetail.route,
                arguments = listOf(
                    navArgument("taskId") { nullable = true },
                    navArgument("selectedDate") { nullable = true; type = NavType.StringType },
                    navArgument("startTime") { nullable = true; type = NavType.StringType },
                    navArgument("endTime") { nullable = true; type = NavType.StringType }
                )
            ) { 
                TaskDetailScreen(navController = navController)
            }
            composable(
                route = Screen.NoteDetail.route,
                arguments = listOf(
                    navArgument("noteId") { nullable = true },
                    navArgument("categoryId") { nullable = true; type = NavType.StringType }
                )
            ) { 
                NoteDetailScreen(navController = navController)
            }
            composable(
                route = Screen.Focus.route,
                arguments = listOf(
                    navArgument("taskId") { nullable = true; type = NavType.StringType }
                )
            ) {
                FocusScreen(navController = navController)
            }
        }
    }
}