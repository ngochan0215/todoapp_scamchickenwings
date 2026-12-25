package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalTodoColors = staticCompositionLocalOf { LightTodoColors }
private val LocalTodoType = staticCompositionLocalOf { DefaultTodoType }
private val LocalTodoShapes = staticCompositionLocalOf { DefaultTodoShapes }

/**
 * The "Calendar sticker book" theme (DESIGN.md). Wraps MaterialTheme, so M3 components pick up the
 * mapped colours, type and shapes, and adds the design tokens M3 has no slot for.
 *
 * darkTheme will come from theme_mode in DataStore once SettingsRepository exists (F03); for now it
 * follows the system. Dynamic colour is off on purpose: the sticker palette is the identity.
 */
@Composable
fun TodoTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTodoColors provides if (darkTheme) DarkTodoColors else LightTodoColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = TodoMaterialTypography,
            shapes = TodoMaterialShapes,
            content = content,
        )
    }
}

/** Design tokens beyond M3: `TodoTheme.colors.brandField`, `TodoTheme.type.headingScreen`, ... */
object TodoTheme {
    val colors: TodoColors
        @Composable @ReadOnlyComposable get() = LocalTodoColors.current
    val type: TodoType
        @Composable @ReadOnlyComposable get() = LocalTodoType.current
    val shapes: TodoShapes
        @Composable @ReadOnlyComposable get() = LocalTodoShapes.current
}
