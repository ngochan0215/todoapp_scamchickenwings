package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestonesTest {
    // Friday 25 December 2026
    private val today = dec(25)

    private fun habit(mask: Int = DaysMask.EVERY_DAY) =
        Habit(1, "Read", null, "book-open", "#FF5C93", mask, dec(1), 1, false)

    private fun earned(current: Int, best: Int = current) =
        Milestones.of(current, best).filter { it.earned }.map { it.days }

    @Test
    fun `a milestone is earned on its day, not the day before`() {
        assertEquals(emptyList<Int>(), earned(6))
        assertEquals(listOf(7), earned(7))
        assertEquals(listOf(7), earned(29))
        assertEquals(listOf(7, 30), earned(30))
        assertEquals(listOf(7, 30), earned(99))
        assertEquals(listOf(7, 30, 100), earned(100))
    }

    @Test
    fun `a broken streak keeps its stickers and counts the next one from the current streak`() {
        assertEquals(listOf(0, 28, 98), Milestones.of(currentStreak = 2, bestStreak = 12).map { it.daysLeft })
        assertEquals(listOf(7), earned(current = 0, best = 12))
    }

    @Test
    fun `milestones follow the streak of a real history, past skipped days`() {
        val logs = (1..8).map { if (it == 4) skipped(dec(it)) else done(dec(it)) }.toTypedArray()
        val history = history(listOf(schedule(dec(1))), *logs)
        val later = dec(12) // 9 to 11 December were missed
        assertEquals(0, StreakCalculator.current(history, later))
        assertEquals(listOf(7), earned(0, StreakCalculator.best(history, later)))
    }

    @Test
    fun `after a broken streak, start again today while today is open`() {
        assertEquals(Comeback(23, today), Comeback.of(habit(), 0, 23, today, openToday = true))
    }

    @Test
    fun `when today is skipped or not a habit day, start again on the next habit day`() {
        assertEquals(dec(26), Comeback.of(habit(), 0, 23, today, openToday = false)?.startAgainOn)
        assertEquals(dec(28), Comeback.of(habit(MON_WED_FRI), 0, 23, today, openToday = false)?.startAgainOn)
        // Fridays only: a week from now
        val fridays = habit(DaysMask.of(listOf(today.dayOfWeek)))
        assertEquals(today.plusWeeks(1), Comeback.of(fridays, 0, 23, today, openToday = false)?.startAgainOn)
    }

    @Test
    fun `no comeback line during a streak or for a habit never completed`() {
        assertNull(Comeback.of(habit(), 1, 23, today, openToday = true))
        assertNull(Comeback.of(habit(), 0, 0, today, openToday = true))
    }
}
