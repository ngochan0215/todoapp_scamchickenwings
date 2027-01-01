package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

// Radii, spacing and motion from design-system.md §3 and §5.

@Immutable
data class TodoShapes(
    /** Checkbox, week mark. */
    val cell: RoundedCornerShape = RoundedCornerShape(7.dp),
    /** Report bars: rounded at the top, flat on the baseline. */
    val bar: RoundedCornerShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
    /** Habit sticker on a day of the sticker page. */
    val smallSticker: RoundedCornerShape = RoundedCornerShape(5.dp),
    /** Icon square on a habit sticker tile. */
    val tileIcon: RoundedCornerShape = RoundedCornerShape(9.dp),
    /** Day cell sticker in the month grid. */
    val dayCell: RoundedCornerShape = RoundedCornerShape(10.dp),
    /** One day of the week strip on the Today header. */
    val weekFrame: RoundedCornerShape = RoundedCornerShape(12.dp),
    /** Buttons, fields, chips. */
    val control: RoundedCornerShape = RoundedCornerShape(14.dp),
    /** Habit sticker. */
    val sticker: RoundedCornerShape = RoundedCornerShape(16.dp),
    /** The date sticker on the Today header. */
    val dateSticker: RoundedCornerShape = RoundedCornerShape(18.dp),
    /** Cards and rows. */
    val page: RoundedCornerShape = RoundedCornerShape(20.dp),
    /** Sheets and dialogs. */
    val sheet: RoundedCornerShape = RoundedCornerShape(28.dp),
    /** Bottom corners of the blue Today header. */
    val header: RoundedCornerShape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp),
    /** Active marker of the navigation bar (56 × 32). */
    val navPill: RoundedCornerShape = RoundedCornerShape(16.dp),
)

internal val DefaultTodoShapes = TodoShapes()

internal val TodoMaterialShapes = with(DefaultTodoShapes) {
    Shapes(extraSmall = cell, small = control, medium = page, large = sheet, extraLarge = sheet)
}

/** Spacing scale 4–48. Use the named roles where one fits. */
object Spacing {
    val x4 = 4.dp
    val x8 = 8.dp
    val x12 = 12.dp
    val x16 = 16.dp
    val x20 = 20.dp
    val x24 = 24.dp
    val x32 = 32.dp
    val x40 = 40.dp
    val x48 = 48.dp

    val screenMargin = x16
    val betweenCards = x8
    val betweenSections = x24
    val minTouchTarget = x48
}

/**
 * Durations in ms. Compose already scales them by the system animator scale, so "remove animations"
 * makes every state change instant.
 */
object Motion {
    /** Press, hover, toggle states. */
    const val QUICK = 100
    /** The sticker landing: the one signature moment. */
    const val STAMP = 200
    /** Screen transitions, a row moving to Done. */
    const val MOVE = 250
    /** Dismissals; exit is faster than enter. */
    const val EXIT = 150
    /** G12, G13: the one-time firework or opening lotus when the day is done. */
    const val CELEBRATE = 900
}
