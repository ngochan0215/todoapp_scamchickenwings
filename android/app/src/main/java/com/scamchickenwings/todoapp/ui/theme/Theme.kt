package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.scamchickenwings.todoapp.domain.model.AppStyle

private val LocalTodoColors = staticCompositionLocalOf { LightTodoColors }
private val LocalAppStyle = staticCompositionLocalOf { AppStyle.BASIC }
private val LocalTodoType = staticCompositionLocalOf { DefaultTodoType }
private val LocalTodoShapes = staticCompositionLocalOf { DefaultTodoShapes }

/**
 * The "Calendar sticker book" theme (DESIGN.md). Wraps MaterialTheme, so M3 components pick up the
 * mapped colours, type and shapes, and adds the design tokens M3 has no slot for.
 *
 * MainActivity passes darkTheme from theme_mode in settings (F10); the default follows the system,
 * for previews. Dynamic colour is off on purpose: the sticker palette is the identity.
 */
@Composable
fun TodoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: AppStyle = AppStyle.BASIC,
    content: @Composable () -> Unit,
) {
    val colors = remember(darkTheme, style) {
        (if (darkTheme) DarkTodoColors else LightTodoColors).withStyle(style, darkTheme)
    }
    CompositionLocalProvider(LocalTodoColors provides colors, LocalAppStyle provides style) {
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
    /** For the artwork that comes with a style (`ui/components/StyleArt.kt`). */
    val style: AppStyle
        @Composable @ReadOnlyComposable get() = LocalAppStyle.current
    val type: TodoType
        @Composable @ReadOnlyComposable get() = LocalTodoType.current
    val shapes: TodoShapes
        @Composable @ReadOnlyComposable get() = LocalTodoShapes.current
}
