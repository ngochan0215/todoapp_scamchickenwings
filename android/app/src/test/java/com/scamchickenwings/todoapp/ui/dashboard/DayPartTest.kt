package com.scamchickenwings.todoapp.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class DayPartTest {
    @Test fun `each hour gets its part of the day`() {
        assertEquals(DayPart.EVENING, DayPart.of(4))
        assertEquals(DayPart.MORNING, DayPart.of(5))
        assertEquals(DayPart.MORNING, DayPart.of(11))
        assertEquals(DayPart.AFTERNOON, DayPart.of(12))
        assertEquals(DayPart.AFTERNOON, DayPart.of(17))
        assertEquals(DayPart.EVENING, DayPart.of(18))
        assertEquals(DayPart.EVENING, DayPart.of(0))
    }
}
