package com.scamchickenwings.todoapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/** Past this the sizes would push the rest of the screen away; the text still grows. */
private const val MAX_SCALE = 1.5f

/**
 * F15: a size from the design that holds text, grown with the phone's font size so the text still
 * fits. For stickers and calendar cells, whose shape is part of the design; anything else uses heightIn.
 */
@Composable
@ReadOnlyComposable
fun Dp.withFontScale(): Dp = this * LocalDensity.current.fontScale.coerceIn(1f, MAX_SCALE)
