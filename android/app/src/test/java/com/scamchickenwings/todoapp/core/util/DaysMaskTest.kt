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
    @Test fun `thứ Hai là bit 0, Chủ nhật là bit 6`() {
        assertEquals(1, DaysMask.bitOf(MONDAY))
        assertEquals(64, DaysMask.bitOf(SUNDAY))
    }

    @Test fun `Thứ Hai, Tư, Sáu không gồm Thứ Ba`() {
        val mask = DaysMask.of(listOf(MONDAY, WEDNESDAY, FRIDAY))
        assertEquals(0b0010101, mask)
        assertTrue(DaysMask.contains(mask, WEDNESDAY))
        assertFalse(DaysMask.contains(mask, TUESDAY))
        assertEquals(setOf(MONDAY, WEDNESDAY, FRIDAY), DaysMask.toDays(mask))
    }

    @Test fun `hằng ngày bằng 127, mask 0 và 128 không hợp lệ`() {
        assertEquals(DaysMask.EVERY_DAY, DaysMask.of(java.time.DayOfWeek.entries))
        assertFalse(DaysMask.isValid(0))
        assertFalse(DaysMask.isValid(128))
    }
}
