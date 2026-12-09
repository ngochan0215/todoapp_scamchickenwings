package com.scamchickenwings.todoapp.ui.navigation

import kotlinx.serialization.Serializable

// Route kiểu an toàn (type-safe) của Navigation Compose. Thêm route khi làm từng màn hình S01–S…
@Serializable object DashboardRoute
@Serializable object HabitListRoute
@Serializable data class HabitDetailRoute(val habitId: Long)
@Serializable data class HabitEditRoute(val habitId: Long? = null)
@Serializable object TodoListRoute
@Serializable data class TodoEditRoute(val todoId: Long? = null)
@Serializable object StatsRoute
@Serializable object SettingsRoute
