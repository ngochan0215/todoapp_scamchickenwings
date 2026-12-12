package com.scamchickenwings.todoapp.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ConvertersTest {
    private val converters = Converters()

    @Test fun `time always has two-digit fields and drops seconds`() {
        assertEquals("09:05", converters.timeToText(LocalTime.of(9, 5, 30)))
        assertEquals(LocalTime.of(9, 5), converters.textToTime("09:05"))
    }

    @Test fun `yyyy-MM-dd dates sort correctly as strings`() {
        val earlier = converters.dateToText(LocalDate.of(2026, 9, 30))!!
        val later = converters.dateToText(LocalDate.of(2026, 10, 1))!!
        assertEquals("2026-09-30", earlier)
        assert(earlier < later)
    }

    @Test fun `null stays null`() {
        assertEquals(null, converters.dateToText(null))
        assertEquals(null, converters.textToTime(null))
    }
}
