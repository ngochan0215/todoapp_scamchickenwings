package com.scamchickenwings.todoapp.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.scamchickenwings.todoapp.R

/** The five tabs of the bottom bar (S01), in order. Every other route hides the bar. */
enum class TopLevelDestination(val route: Any, @DrawableRes val icon: Int, @StringRes val label: Int) {
    Today(DashboardRoute, R.drawable.ic_nav_today, R.string.nav_today),
    Habits(HabitListRoute, R.drawable.ic_nav_habits, R.string.nav_habits),
    Todos(TodoListRoute, R.drawable.ic_nav_todos, R.string.nav_todos),
    Report(StatsRoute, R.drawable.ic_nav_report, R.string.nav_report),
    Settings(SettingsRoute, R.drawable.ic_nav_settings, R.string.nav_settings),
}
