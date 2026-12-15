package com.scamchickenwings.todoapp.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test

class StickerColorTest {

    @Test
    fun `stored hex maps back to its sticker colour, any case`() {
        assertEquals(StickerColor.Teal, StickerColor.fromHex("#2EC4B6"))
        assertEquals(StickerColor.Teal, StickerColor.fromHex("#2ec4b6"))
    }

    @Test
    fun `colour outside the palette falls back to pink`() {
        assertEquals(StickerColor.Pink, StickerColor.fromHex("#4CAF50"))
        assertEquals(StickerColor.Pink, StickerColor.fromHex(""))
    }

    @Test
    fun `every hex matches its colour value`() {
        StickerColor.entries.forEach { sticker ->
            assertEquals(sticker.hex.removePrefix("#").toInt(16), sticker.color.toArgb() and 0xFFFFFF)
        }
    }
}
