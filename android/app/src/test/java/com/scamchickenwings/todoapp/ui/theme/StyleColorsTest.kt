package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.scamchickenwings.todoapp.domain.model.AppStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** G12, G13 */
class StyleColorsTest {
    private val modes = listOf(LightTodoColors to false, DarkTodoColors to true)

    @Test fun `text on a style's colours has a contrast of at least 4,5`() {
        for (style in listOf(AppStyle.TET, AppStyle.SEN)) for ((base, dark) in modes) {
            val colors = base.withStyle(style, dark)
            val pairs = listOf(
                colors.onBrandField to colors.brandField,
                colors.onCalendarStrip to colors.calendarStrip,
                colors.stickerInkBlue to colors.stickerEdge,
            )
            for ((text, ground) in pairs) assertTrue("$style dark=$dark $text on $ground", contrast(text, ground) >= 4.5f)
        }
    }

    @Test fun `a style leaves every other colour alone, and basic changes nothing`() {
        for ((base, dark) in modes) {
            assertEquals(base, base.withStyle(AppStyle.BASIC, dark))
            for (style in AppStyle.entries) {
                val undone = base.withStyle(style, dark).copy(
                    brandField = base.brandField,
                    calendarStrip = base.calendarStrip,
                    onCalendarStrip = base.onCalendarStrip,
                    stickerInkBlue = base.stickerInkBlue,
                )
                assertEquals(base, undone)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }
}
