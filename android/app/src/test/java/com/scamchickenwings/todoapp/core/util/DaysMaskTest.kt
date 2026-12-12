package com.scamchickenwings.todoapp.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY

class DaysMaskTest {
    @Test fun `Monday is bit 0, Sunday is bit 6`() {
        assertEquals(1, DaysMask.bitOf(MONDAY))
        assertEquals(64, DaysMask.bitOf(SUNDAY))
    }

    @Test fun `Monday, Wednesday, Friday does not include Tuesday`() {
        val mask = DaysMask.of(listOf(MONDAY, WEDNESDAY, FRIDAY))
        assertEquals(0b0010101, mask)
        assertTrue(DaysMask.contains(mask, WEDNESDAY))
        assertFalse(DaysMask.contains(mask, TUESDAY))
        assertEquals(setOf(MONDAY, WEDNESDAY, FRIDAY), DaysMask.toDays(mask))
    }

    @Test fun `every day is 127, masks 0 and 128 are invalid`() {
        assertEquals(DaysMask.EVERY_DAY, DaysMask.of(java.time.DayOfWeek.entries))
        assertFalse(DaysMask.isValid(0))
        assertFalse(DaysMask.isValid(128))
    }
}
