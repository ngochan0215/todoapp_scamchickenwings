package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** C07 */
class StreakHighlightTest {
    private val today = dec(25)

    private fun habit(id: Long) = Habit(id, "Habit $id", null, "star", "#FF5C93", DaysMask.EVERY_DAY, dec(1), 1, false)

    /** Each habit with the days of December it was done. */
    private fun highlight(vararg doneDays: IntRange): StreakHighlight? {
        val histories = doneDays.withIndex().associate { (index, days) ->
            val logs: Array<HabitLog> = days.map { done(dec(it)) }.toTypedArray()
            habit(index + 1L) to history(listOf(schedule(dec(1))), *logs)
        }
        return StreakHighlight.of(histories, today)
    }

    @Test fun `the longest running streak wins, not the best one of the past`() {
        val top = highlight(20..25, 1..20, 15..25)!!
        assertEquals(3L, top.habit.id)
        assertEquals(11, top.days)
        assertEquals(false, top.openToday)
    }

    @Test fun `a streak not yet done today still counts and says so`() {
        val top = highlight(20..24)!!
        assertEquals(5, top.days)
        assertEquals(true, top.openToday)
    }

    @Test fun `equal streaks go to the first habit`() {
        assertEquals(1L, highlight(20..25, 20..25)!!.habit.id)
    }

    @Test fun `nothing is highlighted under three days or without habits`() {
        assertNull(highlight(24..25))
        assertEquals(3, highlight(23..25)!!.days)
        assertNull(highlight())
    }
}
