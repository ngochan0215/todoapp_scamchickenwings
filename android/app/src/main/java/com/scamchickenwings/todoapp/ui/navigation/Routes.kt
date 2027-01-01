package com.scamchickenwings.todoapp.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes. Add routes as each screen S01–S… is built
@Serializable object DashboardRoute
@Serializable object HabitListRoute
@Serializable data class HabitDetailRoute(val habitId: Long)
@Serializable data class HabitEditRoute(val habitId: Long? = null)
@Serializable object ArchivedHabitsRoute
@Serializable object TodoListRoute
@Serializable data class TodoDetailRoute(val todoId: Long)
@Serializable data class TodoEditRoute(val todoId: Long? = null, val categoryId: Long? = null)
@Serializable object CategoryListRoute
@Serializable data class CategoryDetailRoute(val categoryId: Long)
@Serializable object PlanRoute
@Serializable object StatsRoute
@Serializable object MonthHeatRoute
@Serializable object StickerPageRoute
@Serializable object SettingsRoute
@Serializable object PermissionsRoute
@Serializable object GoogleCalendarRoute
@Serializable object BackupRoute
@Serializable object HabitBreakRoute
/** G04: with a habit or a todo to focus on, or neither to go back to the timer that is on. */
@Serializable data class FocusRoute(val habitId: Long? = null, val todoId: Long? = null)
