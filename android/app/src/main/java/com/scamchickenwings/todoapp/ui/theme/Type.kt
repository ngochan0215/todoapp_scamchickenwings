package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.scamchickenwings.todoapp.R

// Type scale from design-system.md §2. Sizes are sp so they follow the system font size.

/** Baloo 2 ExtraBold only: dates, screen titles and big numbers. The bundled file is a static 800 cut. */
val Baloo2 = FontFamily(Font(R.font.baloo2_extrabold, FontWeight.ExtraBold))

/** Everything else. Vietnamese marks need the generous line heights below. */
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
)

// Centre text in its line box and keep the full height, so stacked marks (ể, ỗ) are never clipped.
private val Lines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun baloo(size: Int, line: Int, tracking: Double) = TextStyle(
    fontFamily = Baloo2, fontWeight = FontWeight.ExtraBold,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em, lineHeightStyle = Lines,
)

private fun vietnam(weight: FontWeight, size: Int, line: Int) = TextStyle(
    fontFamily = BeVietnamPro, fontWeight = weight,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp, lineHeightStyle = Lines,
)

/** The design's named styles. Screens use these through [TodoTheme.type]; M3 components get [TodoMaterialTypography]. */
@Immutable
data class TodoType(
    val displayDay: TextStyle = baloo(44, 48, -0.01),
    val displayStat: TextStyle = baloo(34, 38, -0.01),
    val headingScreen: TextStyle = baloo(30, 36, -0.005),
    val headingSection: TextStyle = vietnam(FontWeight.Bold, 18, 26),
    val bodyLarge: TextStyle = vietnam(FontWeight.Medium, 16, 24),
    val bodyLargeDone: TextStyle = bodyLarge.copy(textDecoration = TextDecoration.LineThrough),
    val bodyDefault: TextStyle = vietnam(FontWeight.Normal, 16, 24),
    val bodySmall: TextStyle = vietnam(FontWeight.Normal, 14, 20),
    /** The status line under the Today headline ("2 habits left today"). */
    val statusLine: TextStyle = vietnam(FontWeight.Medium, 14, 20),
    val labelLarge: TextStyle = vietnam(FontWeight.SemiBold, 16, 24),
    val labelDefault: TextStyle = vietnam(FontWeight.SemiBold, 14, 20),
    /** The smallest text allowed anywhere. */
    val labelSmall: TextStyle = vietnam(FontWeight.Medium, 12, 16),
    /** Numeral inside the date sticker component only. */
    val stickerNumeral: TextStyle = baloo(60, 60, -0.01),
    /**
     * Labels on stickers and the week strip: month strip, weekday letters, "2/4" counts. Figma sets
     * them in Be Vietnam Pro ExtraBold, which is not bundled, so the Bold cut stands in.
     */
    val stickerLabel: TextStyle = vietnam(FontWeight.Bold, 12, 16),
    /** "DEC 2026" on the date sticker's month strip: spaced capitals. */
    val stickerMonth: TextStyle = stickerLabel.copy(letterSpacing = 0.08.em),
    /** Habit name on a sticker tile, and the weekday on the date sticker. */
    val tileTitle: TextStyle = vietnam(FontWeight.Bold, 13, 17),
    /** Second line of a sticker tile: "Done 07:40", "Tap to stick". */
    val tileDetail: TextStyle = vietnam(FontWeight.SemiBold, 12, 16),
)

internal val DefaultTodoType = TodoType()

/** M3 slots filled from the design styles, so stock components (dialogs, fields, snackbars) match. */
internal val TodoMaterialTypography = with(DefaultTodoType) {
    Typography(
        displayLarge = displayDay,
        displayMedium = displayStat,
        displaySmall = headingScreen,
        headlineLarge = headingScreen,
        headlineMedium = headingScreen,
        headlineSmall = headingSection,
        titleLarge = headingSection,
        titleMedium = bodyLarge,
        titleSmall = labelDefault,
        bodyLarge = bodyDefault,
        bodyMedium = bodySmall,
        bodySmall = labelSmall,
        labelLarge = labelLarge,
        labelMedium = labelDefault,
        labelSmall = labelSmall,
    )
}
