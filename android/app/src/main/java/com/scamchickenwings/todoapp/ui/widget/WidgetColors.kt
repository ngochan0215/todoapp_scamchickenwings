package com.scamchickenwings.todoapp.ui.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.ui.theme.DarkColorScheme
import com.scamchickenwings.todoapp.ui.theme.DarkTodoColors
import com.scamchickenwings.todoapp.ui.theme.LightColorScheme
import com.scamchickenwings.todoapp.ui.theme.LightTodoColors

/**
 * The theme's colours for the widget, which TodoTheme can't reach. System mode carries both sets, so
 * the launcher swaps them without an update.
 */
class WidgetColors(private val mode: ThemeMode) {
    val surface = pick(LightColorScheme.surface, DarkColorScheme.surface)
    val onSurface = pick(LightColorScheme.onSurface, DarkColorScheme.onSurface)
    val onSurfaceVariant = pick(LightColorScheme.onSurfaceVariant, DarkColorScheme.onSurfaceVariant)
    val stickerSlot = pick(LightTodoColors.stickerSlot, DarkTodoColors.stickerSlot)
    val stickerOn = pick(LightTodoColors.stickerOn, DarkTodoColors.stickerOn)
    val schedule = pick(LightTodoColors.scheduleFg, DarkTodoColors.scheduleFg)
    val sunken = pick(LightTodoColors.sunken, DarkTodoColors.sunken)

    private fun pick(light: Color, dark: Color): ColorProvider = when (mode) {
        ThemeMode.SYSTEM -> ColorProvider(day = light, night = dark)
        ThemeMode.LIGHT -> ColorProvider(light)
        ThemeMode.DARK -> ColorProvider(dark)
    }
}
