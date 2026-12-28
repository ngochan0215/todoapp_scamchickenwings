package com.scamchickenwings.todoapp.ui.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.Completion
import com.scamchickenwings.todoapp.domain.stats.DayResult
import com.scamchickenwings.todoapp.domain.stats.historiesOf
import com.scamchickenwings.todoapp.ui.stats.month.firstMonth
import com.scamchickenwings.todoapp.ui.stats.month.heatHabits
import com.scamchickenwings.todoapp.ui.stats.month.heatWeeks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthHeatTest {
    private val december = YearMonth.of(2026, 12)
    private val today = december.atDay(17)
    private val read = habit(1, december.atDay(1))
    private val run = habit(2, december.atDay(10))
    private val histories = historiesOf(
        listOf(read, run),
        listOf(read, run).map { HabitSchedule(it.id, it.startDate, it.daysMask, 1) },
        listOf(log(1, 9), log(1, 10), log(2, 11), log(1, 11), log(1, 12, HabitLogStatus.SKIPPED), log(2, 12)),
    )

    private val days = heatWeeks(histories.values, december, DayOfWeek.MONDAY, today).flatten()
        .filterNotNull().associateBy { it.date.dayOfMonth }

    @Test fun `each day counts the habits due that day`() {
        assertEquals(Completion(1, 1), days.getValue(9).completion)
        assertEquals(Completion(1, 2), days.getValue(10).completion)
        assertEquals(Completion(2, 2), days.getValue(11).completion)
        assertEquals("a skip leaves the count", Completion(1, 1), days.getValue(12).completion)
        assertEquals(Completion(0, 2), days.getValue(13).completion)
        assertEquals("later days are not due", Completion.NONE, days.getValue(18).completion)
    }

    @Test fun `only a day with something due can be all done`() {
        assertTrue(days.getValue(11).allDone)
        assertFalse(days.getValue(10).allDone)
        assertFalse(days.getValue(18).allDone)
    }

    @Test fun `a day lists the habits that were on`() {
        assertEquals(listOf(read), heatHabits(histories, december.atDay(9)).map { it.habit })
        assertEquals(
            listOf(DayResult.SKIPPED, DayResult.COMPLETED),
            heatHabits(histories, december.atDay(12)).map { it.result },
        )
    }

    @Test fun `months go back to the first habit, never past this month`() {
        assertEquals(YearMonth.of(2026, 10), firstMonth(listOf(read, habit(3, LocalDate.of(2026, 10, 5))), today))
        assertEquals(december, firstMonth(emptyList(), today))
        assertEquals(december, firstMonth(listOf(habit(3, LocalDate.of(2027, 1, 5))), today))
    }

    private fun habit(id: Long, start: LocalDate) =
        Habit(id, "Habit $id", null, "star", "#FF5C93", DaysMask.EVERY_DAY, start, 1, false)

    private fun log(id: Long, day: Int, status: HabitLogStatus = HabitLogStatus.DONE) =
        HabitLog(habitId = id, date = december.atDay(day), status = status, count = 1, note = null, loggedAt = 0)
}
