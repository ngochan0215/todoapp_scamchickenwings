package com.scamchickenwings.todoapp.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {
    private val today = dec(15)

    @Test
    fun `today not checked in yet keeps the streak up to yesterday`() {
        val h = history(listOf(schedule(dec(1))), done(dec(12)), done(dec(13)), done(dec(14)))
        assertEquals(3, StreakCalculator.current(h, today))
    }

    @Test
    fun `today checked in adds to the streak`() {
        val h = history(listOf(schedule(dec(1))), done(dec(14)), done(dec(15)))
        assertEquals(2, StreakCalculator.current(h, today))
    }

    @Test
    fun `a skipped day between two completed days neither breaks nor adds`() {
        val h = history(listOf(schedule(dec(1))), done(dec(12)), skipped(dec(13)), done(dec(14)))
        assertEquals(2, StreakCalculator.current(h, today))
    }

    @Test
    fun `an unscheduled Tuesday does not break a Mon Wed Fri streak`() {
        // Dec 1 is a Tuesday, so the habit's first scheduled day is Wednesday Dec 2, which was missed.
        val h = history(
            listOf(schedule(dec(1), MON_WED_FRI)),
            done(dec(7)), done(dec(9)), done(dec(11)), done(dec(14)),
        )
        assertEquals(4, StreakCalculator.current(h, today))
    }

    @Test
    fun `5 of a target of 8 does not complete the day`() {
        val h = history(listOf(schedule(dec(1), target = 8)), done(dec(13), count = 8), done(dec(14), count = 5))
        assertEquals(DayResult.NOT_COMPLETED, h.resultOn(dec(14)))
        assertEquals(0, StreakCalculator.current(h, today))
    }

    @Test
    fun `a partly done today does not break the streak`() {
        val h = history(listOf(schedule(dec(1), target = 8)), done(dec(14), count = 8), done(dec(15), count = 5))
        assertEquals(1, StreakCalculator.current(h, today))
    }

    @Test
    fun `a streak across a schedule change judges each day by its own schedule`() {
        // Mon/Wed/Fri until Dec 13, then every day: Sat 12 and Sun 13 were not due, Fri Dec 4 was missed.
        val h = history(
            listOf(schedule(dec(1), MON_WED_FRI), schedule(dec(14))),
            done(dec(7)), done(dec(9)), done(dec(11)), done(dec(14)),
        )
        assertEquals(4, StreakCalculator.current(h, today))
    }

    @Test
    fun `changing to every day keeps the streak of earlier weeks`() {
        val logs = arrayOf(done(dec(7)), done(dec(9)), done(dec(11)))
        val before = history(listOf(schedule(dec(1), MON_WED_FRI)), *logs)
        val after = history(listOf(schedule(dec(1), MON_WED_FRI), schedule(dec(14))), *logs)
        assertEquals(3, StreakCalculator.current(before, dec(13)))
        assertEquals(3, StreakCalculator.current(after, dec(13)))
        assertEquals(StreakCalculator.best(before, dec(13)), StreakCalculator.best(after, dec(13)))
    }

    @Test
    fun `raising the target from 3 to 8 keeps old days with 3 completed`() {
        val h = history(
            listOf(schedule(dec(1), target = 3), schedule(dec(14), target = 8)),
            done(dec(13), count = 3), done(dec(14), count = 3),
        )
        assertEquals(DayResult.COMPLETED, h.resultOn(dec(13)))
        assertEquals(DayResult.NOT_COMPLETED, h.resultOn(dec(14)))
    }

    @Test
    fun `best streak is the longest run, skips included`() {
        // Done 1 to 4, missed 5, done 6 and 7, skipped 8, done 9; today is the 10th.
        val h = history(
            listOf(schedule(dec(1))),
            done(dec(1)), done(dec(2)), done(dec(3)), done(dec(4)),
            done(dec(6)), done(dec(7)), skipped(dec(8)), done(dec(9)),
        )
        assertEquals(4, StreakCalculator.best(h, dec(10)))
        assertEquals(3, StreakCalculator.current(h, dec(10)))
    }

    @Test
    fun `before the start date there is no streak`() {
        val h = history(listOf(schedule(dec(20))))
        assertEquals(0, StreakCalculator.current(h, today))
        assertEquals(0, StreakCalculator.best(h, today))
    }
}
