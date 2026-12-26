package com.scamchickenwings.todoapp.core.time

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LunarCalendarTest {
    private fun lunar(y: Int, m: Int, d: Int) = LunarCalendar.fromSolar(LocalDate.of(y, m, d))

    @Test fun `Tết falls on the Vietnamese new year days`() {
        assertEquals(LunarDate(1, 1, 2023), lunar(2023, 1, 22))
        assertEquals(LunarDate(1, 1, 2024), lunar(2024, 2, 10))
        assertEquals(LunarDate(1, 1, 2025), lunar(2025, 1, 29))
        assertEquals(LunarDate(1, 1, 2026), lunar(2026, 2, 17))
        assertEquals(LunarDate(1, 1, 2027), lunar(2027, 2, 6))
    }

    @Test fun `the day before Tết is the last day of month 12 of the old year`() {
        val eve = lunar(2026, 2, 16)
        assertEquals(12, eve.month)
        assertEquals(2025, eve.year)
        assertTrue(eve.day in 29..30)
    }

    @Test fun `Vietnam's UTC+7 calendar differs from China's where it should`() {
        // China had Tết on 20 Feb 1985 and 18 Feb 2007; Vietnam on 21 Jan 1985 and 17 Feb 2007.
        assertEquals(LunarDate(1, 1, 1985), lunar(1985, 1, 21))
        assertEquals(LunarDate(1, 1, 2007), lunar(2007, 2, 17))
    }

    @Test fun `leap months are marked`() {
        // 2023 had a leap month 2, 2025 a leap month 6.
        assertEquals(LunarDate(1, 2, 2023, isLeapMonth = true), lunar(2023, 3, 22))
        assertEquals(LunarDate(1, 6, 2025, isLeapMonth = true), lunar(2025, 7, 25))
        assertFalse(lunar(2025, 6, 25).isLeapMonth)
    }

    @Test fun `mid-autumn is the full moon of month 8`() {
        val midAutumn = lunar(2025, 10, 6)
        assertEquals(LunarDate(15, 8, 2025), midAutumn)
        assertTrue(midAutumn.isFullMoon)
        assertTrue(lunar(2025, 9, 22).isNewMoon)
    }

    @Test fun `a new moon just after midnight in Vietnam starts the month that day`() {
        // New moons at 00:23 (22 Mar 2023) and 00:37 (13 Aug 2026) Vietnam time; a less precise
        // formula puts both on the day before.
        assertEquals(LunarDate(30, 2, 2023), lunar(2023, 3, 21))
        assertEquals(LunarDate(30, 6, 2026), lunar(2026, 8, 12))
        assertEquals(LunarDate(1, 7, 2026), lunar(2026, 8, 13))
        // 2020's leap month 4 started on 23 May.
        assertEquals(LunarDate(1, 4, 2020, isLeapMonth = true), lunar(2020, 5, 23))
    }

    @Test fun `the dates on the Figma frames`() {
        assertEquals(LunarDate(9, 11, 2026), lunar(2026, 12, 17))
        assertEquals(LunarDate(15, 11, 2026), lunar(2026, 12, 23))
        assertEquals(LunarDate(1, 12, 2026), lunar(2027, 1, 8))
    }
}
