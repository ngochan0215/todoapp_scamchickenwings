package com.scamchickenwings.todoapp.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.scamchickenwings.todoapp.BuildConfig
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.reminder.ReminderLink
import com.scamchickenwings.todoapp.ui.category.CategoryDetailRoute as CategoryDetailScreenRoute
import com.scamchickenwings.todoapp.ui.category.CategoryListRoute as CategoryListScreenRoute
import com.scamchickenwings.todoapp.ui.components.TodoBottomBar
import com.scamchickenwings.todoapp.ui.components.TodoBottomBarItem
import com.scamchickenwings.todoapp.ui.dashboard.DashboardRoute as DashboardScreenRoute
import com.scamchickenwings.todoapp.ui.focus.FocusRoute as FocusScreenRoute
import com.scamchickenwings.todoapp.ui.habit.archived.ArchivedHabitsRoute as ArchivedHabitsScreenRoute
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailRoute as HabitDetailScreenRoute
import com.scamchickenwings.todoapp.ui.habit.edit.HabitEditRoute as HabitEditScreenRoute
import com.scamchickenwings.todoapp.ui.habit.list.HabitListRoute as HabitListScreenRoute
import com.scamchickenwings.todoapp.ui.habit.rest.HabitBreakRoute as HabitBreakScreenRoute
import com.scamchickenwings.todoapp.ui.plan.PlanRoute as PlanScreenRoute
import com.scamchickenwings.todoapp.ui.report.stickers.StickerPageRoute as StickerPageScreenRoute
import com.scamchickenwings.todoapp.ui.settings.PermissionsRoute as PermissionsScreenRoute
import com.scamchickenwings.todoapp.ui.settings.SettingsRoute as SettingsScreenRoute
import com.scamchickenwings.todoapp.ui.settings.backup.BackupRoute as BackupScreenRoute
import com.scamchickenwings.todoapp.ui.settings.calendar.GoogleCalendarRoute as GoogleCalendarScreenRoute
import com.scamchickenwings.todoapp.ui.stats.month.MonthHeatRoute as MonthHeatScreenRoute
import com.scamchickenwings.todoapp.ui.stats.report.ReportRoute as ReportScreenRoute
import com.scamchickenwings.todoapp.ui.todo.detail.TodoDetailRoute as TodoDetailScreenRoute
import com.scamchickenwings.todoapp.ui.todo.edit.TodoEditRoute as TodoEditScreenRoute
import com.scamchickenwings.todoapp.ui.todo.list.TodoListRoute as TodoListScreenRoute

/** [link] is what a tapped notification opens (D04); [onLinkOpened] is called once it is on screen. */
@Composable
fun AppNavHost(
    link: ReminderLink? = null,
    onLinkOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val currentTab = TopLevelDestination.entries.firstOrNull { destination.isOn(it) }
    // H01; null when the app was built without a planner server
    val onOpenPlanner: (() -> Unit)? = if (BuildConfig.PLANNER_URL.isEmpty()) null else ({ navController.navigate(PlanRoute) })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Shown on the five top-level screens only; detail and form screens hide it.
            if (currentTab != null) {
                TodoBottomBar {
                    TopLevelDestination.entries.forEach { tab ->
                        TodoBottomBarItem(
                            selected = tab == currentTab,
                            onClick = { navController.navigateToTab(tab) },
                            icon = tab.icon,
                            label = stringResource(tab.label),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        // Today's blue header runs up behind the status bar, so the top inset is left to each screen.
        val topInset = innerPadding.calculateTopPadding()
        val belowStatusBar = Modifier.padding(top = topInset)
        val layoutDirection = LocalLayoutDirection.current
        NavHost(
            navController = navController,
            startDestination = DashboardRoute,
            modifier = Modifier
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding(),
                )
                // So imePadding() in a screen adds only the part of the keyboard above the bottom bar.
                .consumeWindowInsets(innerPadding),
        ) {
            composable<DashboardRoute> {
                DashboardScreenRoute(
                    topInset = topInset,
                    onAddTodo = { navController.navigate(TodoEditRoute()) },
                    onOpenTodo = { id -> navController.navigate(TodoDetailRoute(id)) },
                    onOpenHabit = { id -> navController.navigate(HabitDetailRoute(id)) },
                    onOpenBreak = { navController.navigate(HabitBreakRoute) },
                    onOpenFocus = { navController.navigate(FocusRoute()) },
                )
            }
            composable<HabitListRoute> {
                Box(belowStatusBar) {
                    HabitListScreenRoute(
                        onAddHabit = { navController.navigate(HabitEditRoute()) },
                        onOpenHabit = { id -> navController.navigate(HabitDetailRoute(id)) },
                        onOpenArchived = { navController.navigate(ArchivedHabitsRoute) },
                        onOpenPlanner = onOpenPlanner,
                    )
                }
            }
            composable<ArchivedHabitsRoute> {
                Box(belowStatusBar) { ArchivedHabitsScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<HabitDetailRoute> {
                Box(belowStatusBar) {
                    HabitDetailScreenRoute(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(HabitEditRoute(habitId = id)) },
                        onFocus = { id -> navController.navigate(FocusRoute(habitId = id)) },
                    )
                }
            }
            composable<HabitEditRoute> {
                Box(belowStatusBar) { HabitEditScreenRoute(onClose = { navController.popBackStack() }) }
            }
            composable<TodoEditRoute> {
                Box(belowStatusBar) { TodoEditScreenRoute(onClose = { navController.popBackStack() }) }
            }
            composable<TodoListRoute> {
                Box(belowStatusBar) {
                    TodoListScreenRoute(
                        onAddTodo = { navController.navigate(TodoEditRoute()) },
                        onOpenTodo = { id -> navController.navigate(TodoDetailRoute(id)) },
                        onOpenCategories = { navController.navigate(CategoryListRoute) },
                        onOpenPlanner = onOpenPlanner,
                    )
                }
            }
            composable<PlanRoute> {
                Box(belowStatusBar) {
                    PlanScreenRoute(
                        onClose = { navController.popBackStack() },
                        onOpenCategory = { id -> navController.navigate(CategoryDetailRoute(id)) },
                    )
                }
            }
            composable<CategoryListRoute> {
                Box(belowStatusBar) {
                    CategoryListScreenRoute(
                        onBack = { navController.popBackStack() },
                        onOpenCategory = { id -> navController.navigate(CategoryDetailRoute(id)) },
                    )
                }
            }
            composable<CategoryDetailRoute> {
                Box(belowStatusBar) {
                    CategoryDetailScreenRoute(
                        onBack = { navController.popBackStack() },
                        onAddTodo = { id -> navController.navigate(TodoEditRoute(categoryId = id)) },
                        onOpenTodo = { id -> navController.navigate(TodoDetailRoute(id)) },
                    )
                }
            }
            composable<TodoDetailRoute> {
                Box(belowStatusBar) {
                    TodoDetailScreenRoute(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(TodoEditRoute(todoId = id)) },
                        onFocus = { id -> navController.navigate(FocusRoute(todoId = id)) },
                    )
                }
            }
            composable<StatsRoute> {
                Box(belowStatusBar) {
                    ReportScreenRoute(
                        onOpenMonth = { navController.navigate(MonthHeatRoute) },
                        onOpenStickers = { navController.navigate(StickerPageRoute) },
                    )
                }
            }
            composable<MonthHeatRoute> {
                Box(belowStatusBar) { MonthHeatScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<StickerPageRoute> {
                Box(belowStatusBar) { StickerPageScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<SettingsRoute> {
                Box(belowStatusBar) {
                    SettingsScreenRoute(
                        onOpenPermissions = { navController.navigate(PermissionsRoute) },
                        onOpenCalendar = { navController.navigate(GoogleCalendarRoute) },
                        onOpenBackup = { navController.navigate(BackupRoute) },
                        onOpenArchived = { navController.navigate(ArchivedHabitsRoute) },
                        onOpenBreak = { navController.navigate(HabitBreakRoute) },
                    )
                }
            }
            composable<HabitBreakRoute> {
                Box(belowStatusBar) { HabitBreakScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<FocusRoute> {
                Box(belowStatusBar) {
                    FocusScreenRoute(
                        onBack = { navController.popBackStack() },
                        onOpenPermissions = { navController.navigate(PermissionsRoute) },
                    )
                }
            }
            composable<BackupRoute> {
                Box(belowStatusBar) { BackupScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<PermissionsRoute> {
                Box(belowStatusBar) { PermissionsScreenRoute(onBack = { navController.popBackStack() }) }
            }
            composable<GoogleCalendarRoute> {
                Box(belowStatusBar) { GoogleCalendarScreenRoute(onBack = { navController.popBackStack() }) }
            }
        }
    }

    LaunchedEffect(link) {
        if (link != null) {
            navController.open(link)
            onLinkOpened()
        }
    }
}

private fun NavDestination?.isOn(tab: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(tab.route::class) } == true

/**
 * D04: S07 or S10 on top of Today, so Back goes there. Over an open form it goes on top of the form
 * instead: what was typed is not lost, and Back returns to it.
 */
private fun NavHostController.open(link: ReminderLink) {
    val onForm = currentDestination?.let { it.hasRoute<HabitEditRoute>() || it.hasRoute<TodoEditRoute>() || it.hasRoute<PlanRoute>() } == true
    if (!onForm) popBackStack(DashboardRoute, inclusive = false)
    when (link) {
        is ReminderLink.Habit -> navigate(HabitDetailRoute(link.id))
        is ReminderLink.Todo -> navigate(TodoDetailRoute(link.id))
        ReminderLink.Focus -> navigate(FocusRoute())
    }
}

/** Standard tab switching: one copy of each tab, its scroll and back stack kept when you leave it. */
private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
