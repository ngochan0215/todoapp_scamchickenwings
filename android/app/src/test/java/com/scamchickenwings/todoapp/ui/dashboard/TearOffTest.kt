package com.scamchickenwings.todoapp.ui.dashboard

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TearOffTest {
    private val day = LocalDate.of(2026, 12, 17)

    @Test fun `the corner peels from 18 00`() {
        assertEquals(TearOff.NOT_YET, TearOff.of(day.atTime(17, 59), torn = null))
        assertEquals(TearOff.READY, TearOff.of(day.atTime(18, 0), torn = null))
        assertEquals(TearOff.READY, TearOff.of(day.atTime(23, 59), torn = day.minusDays(1)))
    }

    @Test fun `once torn off, the day stays wrapped up until midnight`() {
        assertEquals(TearOff.WRAPPED, TearOff.of(day.atTime(20, 0), torn = day))
        assertEquals(TearOff.NOT_YET, TearOff.of(day.plusDays(1).atTime(0, 0), torn = day))
    }
}
