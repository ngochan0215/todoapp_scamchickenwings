package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.scamchickenwings.todoapp.domain.model.AppStyle

// Values from DESIGN.md and docs/design/design-system.md §1 ("Calendar sticker book").
// Screens never use these hex values directly: they read MaterialTheme.colorScheme or TodoTheme.colors.

/**
 * Design tokens with no Material 3 slot (design-system.md §9). Read them through [TodoTheme.colors].
 *
 * The brand field marks "where you are" (Today header, active tab). Anything that means "scheduled"
 * uses [scheduleFg] instead, and red is only for overdue, errors and delete.
 */
@Immutable
data class TodoColors(
    val brandField: Color,
    val onBrandField: Color,
    /** Month strip of the date sticker only. */
    val calendarStrip: Color,
    val onCalendarStrip: Color,
    /** White die-cut edge of a sticker; body of the date sticker and today's week frame. */
    val stickerEdge: Color,
    /** Ticks and text on every sticker colour, in both modes. */
    val stickerOn: Color,
    /** Dashed outline of an empty sticker slot. */
    val stickerSlot: Color,
    /** Date numeral and today label on light sticker paper. */
    val stickerInkBlue: Color,
    val fabFill: Color,
    val fabOn: Color,
    val sunken: Color,
    val textDisabled: Color,
    val highlightFill: Color,
    val highlightOn: Color,
    val scheduleFg: Color,
    val scheduleContainer: Color,
    val doneFg: Color,
    val doneContainer: Color,
    val overdueFg: Color,
    val overdueContainer: Color,
    val attentionFg: Color,
    val attentionContainer: Color,
    /** Shadow colour of stickers (ink navy); apply the 20–28 % alpha at the use site. */
    val stickerShadow: Color,
    /** Week frame on the Today header for a past day (Figma #00051F at 16 %). */
    val weekFrame: Color,
    /** Week frame for a day still ahead (#00051F at 8 %). */
    val weekFrameFuture: Color,
    /** Binding holes under the date sticker's month strip. */
    val perforation: Color,
    /** Wash behind the icon on a done habit sticker tile (white at 55 %). */
    val stickerIconWash: Color,
    /** G01: the back of the date sticker's peeled corner (paper/300 in both modes, as the sticker stays light paper). */
    val stickerFold: Color,
)

/**
 * The eight colours a user can give a habit, the same in light and dark. Text and ticks on them are
 * always [TodoColors.stickerOn]. `habits.color` stores [hex].
 */
enum class StickerColor(val hex: String, val color: Color) {
    Pink("#FF5C93", Color(0xFFFF5C93)),
    Orange("#FF8A3D", Color(0xFFFF8A3D)),
    Lime("#C8F03C", Color(0xFFC8F03C)),
    Teal("#2EC4B6", Color(0xFF2EC4B6)),
    Sky("#4DA8FF", Color(0xFF4DA8FF)),
    Violet("#7B6CFF", Color(0xFF7B6CFF)),
    Orchid("#C86BFA", Color(0xFFC86BFA)),
    Pebble("#8A93A8", Color(0xFF8A93A8));

    companion object {
        /** A colour outside the palette (older or imported data) falls back to [Pink], the default done sticker. */
        fun fromHex(hex: String): StickerColor = entries.firstOrNull { it.hex.equals(hex, ignoreCase = true) } ?: Pink
    }
}

private object Palette {
    val white = Color(0xFFFFFFFF)
    val paper100 = Color(0xFFF4F5FB)
    val paper200 = Color(0xFFE9EBF7)
    val paper300 = Color(0xFFD8DCEE)
    val graphite300 = Color(0xFFA9AFC8)
    val graphite400 = Color(0xFF9097B2)
    val graphite500 = Color(0xFF767D99)
    val graphite550 = Color(0xFF6E7591)
    val graphite600 = Color(0xFF565D78)
    val graphite700 = Color(0xFF454B63)
    val ink50 = Color(0xFFEEF0FA)
    val ink600 = Color(0xFF2C2F45)
    val ink700 = Color(0xFF22243A)
    val ink800 = Color(0xFF1A1C2E)
    val ink850 = Color(0xFF16161D)
    val ink900 = Color(0xFF111225)
    val ink950 = Color(0xFF0B0C18)
    val blue100 = Color(0xFFE1E8FF)
    val blue300 = Color(0xFF9DB4FF)
    val blue500 = Color(0xFF2D5BFF)
    val blue600 = Color(0xFF2346E0)
    val blue900 = Color(0xFF1B2F80)
    val green100 = Color(0xFFDDF7C4)
    val green300 = Color(0xFFA6E86B)
    val green600 = Color(0xFF2F7A12)
    val green900 = Color(0xFF23401A)
    val red100 = Color(0xFFFFE3E6)
    val red300 = Color(0xFFFF8E99)
    val red500 = Color(0xFFE0303F)
    val red600 = Color(0xFFC42232)
    val red900 = Color(0xFF5A1B22)
    val amber100 = Color(0xFFFFF0C2)
    val amber300 = Color(0xFFFFCB4D)
    val amber700 = Color(0xFF8A4B00)
    val amber900 = Color(0xFF4D3508)
    val lime = Color(0xFFC8F03C)
    val frameTint = Color(0x2900051F)
    val frameTintFuture = Color(0x1400051F)
    val iconWash = Color(0x8CFFFFFF)
}

internal val LightTodoColors = with(Palette) {
    TodoColors(
        brandField = blue500, onBrandField = white, calendarStrip = red500, onCalendarStrip = white,
        stickerEdge = white, stickerOn = ink850, stickerSlot = graphite500, stickerInkBlue = blue500,
        fabFill = ink850, fabOn = lime, sunken = paper200, textDisabled = graphite400,
        highlightFill = lime, highlightOn = ink850,
        scheduleFg = blue600, scheduleContainer = blue100,
        doneFg = green600, doneContainer = green100,
        overdueFg = red600, overdueContainer = red100,
        attentionFg = amber700, attentionContainer = amber100,
        stickerShadow = ink900,
        weekFrame = frameTint, weekFrameFuture = frameTintFuture,
        perforation = paper300, stickerIconWash = iconWash, stickerFold = paper300,
    )
}

internal val DarkTodoColors = with(Palette) {
    TodoColors(
        brandField = blue600, onBrandField = white, calendarStrip = red600, onCalendarStrip = white,
        stickerEdge = ink50, stickerOn = ink850, stickerSlot = graphite500, stickerInkBlue = blue600,
        fabFill = lime, fabOn = ink850, sunken = ink950, textDisabled = graphite600,
        highlightFill = lime, highlightOn = ink850,
        scheduleFg = blue300, scheduleContainer = blue900,
        doneFg = green300, doneContainer = green900,
        overdueFg = red300, overdueContainer = red900,
        attentionFg = amber300, attentionContainer = amber900,
        stickerShadow = Color.Black,
        // The date sticker is light paper in both modes, so its holes keep the light rule colour.
        weekFrame = frameTint, weekFrameFuture = frameTintFuture,
        perforation = paper300, stickerIconWash = iconWash, stickerFold = paper300,
    )
}

/**
 * G12, G13 (design-system.md §1.3 and §1.4): a style changes only the "you are here" colours. Its red or
 * teal is a field like the brand blue, never a status.
 */
internal fun TodoColors.withStyle(style: AppStyle, dark: Boolean): TodoColors = when (style) {
    AppStyle.BASIC -> this
    AppStyle.TET -> copy(
        brandField = Color(if (dark) 0xFF6E1A20 else 0xFF96262C),
        calendarStrip = Color(if (dark) 0xFFF2B632 else 0xFFFFCB4D),
        onCalendarStrip = Color(0xFF5A1B22),
        stickerInkBlue = Color(0xFF96262C),
    )
    AppStyle.SEN -> copy(
        brandField = Color(if (dark) 0xFF184642 else 0xFF24625D),
        calendarStrip = Color(if (dark) 0xFFE59DB6 else 0xFFF4B3C8),
        onCalendarStrip = Color(0xFF4E1A33),
        stickerInkBlue = Color(0xFF24625D),
    )
}

// Mapping from design-system.md §9. primary is the ink action colour, not the brand blue.
// surfaceTint is transparent because the design is flat: depth comes from tone, not tinted elevation.
// Note: ModalBottomSheet defaults to surfaceContainerLow (sunken here); sheets pass surfaceContainerHigh.
internal val LightColorScheme: ColorScheme = with(Palette) {
    lightColorScheme(
        primary = ink850, onPrimary = white,
        primaryContainer = paper200, onPrimaryContainer = ink850,
        inversePrimary = blue300,
        secondary = blue600, onSecondary = white,
        secondaryContainer = blue100, onSecondaryContainer = blue600,
        tertiary = amber700, onTertiary = white,
        tertiaryContainer = amber100, onTertiaryContainer = amber700,
        background = paper100, onBackground = ink850,
        surface = white, onSurface = ink850,
        surfaceVariant = paper200, onSurfaceVariant = graphite700,
        surfaceTint = Color.Transparent,
        inverseSurface = ink850, inverseOnSurface = white,
        error = red600, onError = white,
        errorContainer = red100, onErrorContainer = red600,
        outline = graphite550, outlineVariant = paper300,
        scrim = ink850,
        surfaceBright = white, surfaceDim = paper200,
        surfaceContainerLowest = white, surfaceContainerLow = paper200,
        surfaceContainer = white, surfaceContainerHigh = white, surfaceContainerHighest = white,
    )
}

internal val DarkColorScheme: ColorScheme = with(Palette) {
    darkColorScheme(
        primary = ink50, onPrimary = ink900,
        primaryContainer = ink950, onPrimaryContainer = ink50,
        inversePrimary = blue600,
        secondary = blue300, onSecondary = ink900,
        secondaryContainer = blue900, onSecondaryContainer = blue300,
        tertiary = amber300, onTertiary = ink900,
        tertiaryContainer = amber900, onTertiaryContainer = amber300,
        background = ink900, onBackground = ink50,
        surface = ink800, onSurface = ink50,
        surfaceVariant = ink950, onSurfaceVariant = graphite300,
        surfaceTint = Color.Transparent,
        inverseSurface = ink50, inverseOnSurface = ink900,
        error = red300, onError = ink900,
        errorContainer = red900, onErrorContainer = red300,
        outline = graphite500, outlineVariant = ink600,
        scrim = ink850,
        surfaceBright = ink700, surfaceDim = ink900,
        surfaceContainerLowest = ink800, surfaceContainerLow = ink950,
        surfaceContainer = ink800, surfaceContainerHigh = ink700, surfaceContainerHighest = ink700,
    )
}
