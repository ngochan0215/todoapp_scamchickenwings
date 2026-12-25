package com.scamchickenwings.todoapp.domain.stats

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeeklyStatsTest {
    private val lastWeek = Week(dec(7))
    private val thisWeek = Week(dec(14))

    @Test
    fun `a habit that starts midweek counts from its start date`() {
        // Starts Thursday the 10th; today is Sunday the 13th.
        val h = history(listOf(schedule(dec(10))), done(dec(10)), done(dec(11)))
        assertEquals(Completion(done = 2, due = 4), WeeklyStats.rate(listOf(h), lastWeek, dec(13)))
    }

    @Test
    fun `days after today are not due`() {
        val h = history(listOf(schedule(dec(1))), done(dec(14)))
        val rate = WeeklyStats.rate(listOf(h), thisWeek, dec(15))
        assertEquals(Completion(done = 1, due = 2), rate)
        assertEquals(50, rate.percent)
    }

    @Test
    fun `every scheduled day skipped leaves nothing due and no percent`() {
        val h = history(listOf(schedule(dec(1), MON_WED_FRI)), skipped(dec(7)), skipped(dec(9)), skipped(dec(11)))
        val rate = WeeklyStats.rate(listOf(h), lastWeek, dec(13))
        assertEquals(Completion.NONE, rate)
        assertNull(rate.percent)
    }

    @Test
    fun `week start day 7 starts the week on Sunday`() {
        assertEquals(dec(13), WeeklyStats.weekOf(dec(15), DayOfWeek.SUNDAY).start)
        assertEquals(dec(13), WeeklyStats.weekOf(dec(13), DayOfWeek.SUNDAY).start)
        assertEquals(dec(19), WeeklyStats.weekOf(dec(13), DayOfWeek.SUNDAY).end)
        assertEquals(dec(7), WeeklyStats.weekOf(dec(13), DayOfWeek.MONDAY).start)
    }

    @Test
    fun `changing to every day keeps the rate of earlier weeks`() {
        val logs = arrayOf(done(dec(7)), done(dec(9)), done(dec(11)))
        val before = history(listOf(schedule(dec(1), MON_WED_FRI)), *logs)
        val after = history(listOf(schedule(dec(1), MON_WED_FRI), schedule(dec(14))), *logs)
        assertEquals(Completion(3, 3), WeeklyStats.rate(listOf(before), lastWeek, dec(15)))
        assertEquals(Completion(3, 3), WeeklyStats.rate(listOf(after), lastWeek, dec(15)))
    }

    @Test
    fun `the rate works over a month too`() {
        // December up to the 15th: 15 days due, 12 done.
        val logs = (1..15).filter { it !in listOf(3, 8, 10) }.map { done(dec(it)) }.toTypedArray()
        val h = history(listOf(schedule(dec(1))), *logs)
        val rate = WeeklyStats.rate(listOf(h), (1..31).map { dec(it) }, dec(15))
        assertEquals(Completion(12, 15), rate)
        assertEquals(80, rate.percent)
    }

    @Test
    fun `per day adds up every habit and ignores logs on unscheduled days`() {
        val daily = history(listOf(schedule(dec(1))), done(dec(14)))
        // A log kept on Tuesday after the schedule changed away from it does not count.
        val mwf = history(listOf(schedule(dec(1), MON_WED_FRI, habitId = 2)), done(dec(15), habitId = 2))
        val days = WeeklyStats.perDay(listOf(daily, mwf), thisWeek, dec(15))
        assertEquals(7, days.size)
        assertEquals(Completion(1, 2), days[0].completion) // Monday: daily done, Mon/Wed/Fri missed
        assertEquals(Completion(0, 1), days[1].completion) // Tuesday: daily still open
        days.drop(2).forEach { assertEquals(Completion.NONE, it.completion) }
    }
}
