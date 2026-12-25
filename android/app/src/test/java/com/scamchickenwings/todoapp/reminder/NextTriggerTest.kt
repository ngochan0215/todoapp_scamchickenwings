package com.scamchickenwings.todoapp.reminder

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextTriggerTest {
    private val hanoi = ZoneId.of("Asia/Ho_Chi_Minh")
    private val monday = LocalDate.of(2026, 12, 14)
    private val seven = LocalTime.of(7, 0)
    private val monFri = DaysMask.of(listOf(MONDAY, FRIDAY))

    @Test fun `later today when the time is still ahead`() {
        assertEquals(monday.atTime(7, 0), next(now = monday.atTime(6, 59)))
    }

    @Test fun `at the very minute it is the next day`() {
        assertEquals(monday.plusDays(1).atTime(7, 0), next(now = monday.atTime(7, 0)))
    }

    @Test fun `only on the habit's days`() {
        assertEquals(monday.plusDays(4).atTime(7, 0), next(mask = monFri, now = monday.atTime(8, 0)))
    }

    @Test fun `a weekly habit whose time has passed waits a week`() {
        assertEquals(monday.plusDays(7).atTime(7, 0), next(mask = DaysMask.of(listOf(MONDAY)), now = monday.atTime(8, 0)))
    }

    @Test fun `not before the start date`() {
        assertEquals(
            monday.plusDays(30).atTime(7, 0),
            next(start = monday.plusDays(30), now = monday.atTime(6, 0)),
        )
    }

    @Test fun `a day already handled is skipped`() {
        assertEquals(monday.plusDays(1).atTime(7, 0), next(now = monday.atTime(6, 0), skipToday = true))
    }

    @Test fun `no days gives no trigger`() {
        assertNull(next(mask = 0, now = monday.atTime(6, 0)))
    }

    @Test fun `a time inside a daylight saving gap still fires that day`() {
        val zone = ZoneId.of("America/New_York")
        val gap = LocalDate.of(2026, 3, 8).atTime(2, 30)
        assertEquals(LocalDate.of(2026, 3, 8).atTime(3, 30), LocalDateTime.ofInstant(NextTrigger.instantOf(gap, zone), zone))
    }

    @Test fun `a snooze is told apart from a regular time`() {
        val wholeMinute = NextTrigger.instantOf(monday.atTime(7, 0), hanoi).toEpochMilli()
        assertFalse(NextTrigger.isSnooze(wholeMinute))
        assertTrue(NextTrigger.isSnooze(NextTrigger.snoozeFrom(wholeMinute)))
        assertTrue(NextTrigger.isSnooze(NextTrigger.snoozeFrom(wholeMinute + 12_345)))
    }

    private fun next(
        mask: Int = DaysMask.EVERY_DAY,
        start: LocalDate = monday.minusDays(30),
        now: LocalDateTime,
        skipToday: Boolean = false,
    ): LocalDateTime? = NextTrigger.forHabit(seven, mask, start, now.atZone(hanoi), skipToday)
        ?.let { LocalDateTime.ofInstant(it, hanoi) }
}
