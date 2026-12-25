package com.scamchickenwings.todoapp.ui.habit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitMonthTest {
    private val december = YearMonth.of(2026, 12)

    // Thursday 17 December 2026
    private val today = LocalDate.of(2026, 12, 17)

    private fun habit(mask: Int = DaysMask.EVERY_DAY, start: LocalDate = LocalDate.of(2026, 12, 1)) =
        Habit(1, "Read", null, "book-open", "#FF5C93", mask, start, 1, false)

    private fun log(day: Int, status: HabitLogStatus = HabitLogStatus.DONE) =
        HabitLog(1, december.atDay(day), status, 1, null, 0)

    private fun grid(habit: Habit = habit(), logs: List<HabitLog> = emptyList(), weekStart: DayOfWeek = MONDAY) =
        monthGrid(habit, logs, december, today, weekStart)

    @Test
    fun `the 1st sits under its weekday and every row has seven slots`() {
        // 1 December 2026 is a Tuesday: one blank before it when weeks start on Monday, two on Sunday.
        val monday = grid()
        assertNull(monday[0][0])
        assertEquals(1, monday[0][1]?.date?.dayOfMonth)
        assertEquals(2, grid(weekStart = SUNDAY)[0].indexOfFirst { it != null })
        assertEquals(listOf(7), monday.map { it.size }.distinct())
        assertEquals(31, monday.flatten().count { it != null })
        assertNull(monday.last().last())
    }

    @Test
    fun `days take the state of their log or of the schedule`() {
        val days = grid(logs = listOf(log(1), log(4, HabitLogStatus.SKIPPED), log(17))).flatten().filterNotNull()
        fun on(day: Int) = days[day - 1].state
        assertEquals(WeekMarkState.Done, on(1))
        assertEquals(WeekMarkState.Skipped, on(4))
        assertEquals(WeekMarkState.Missed, on(5))
        assertEquals(WeekMarkState.Done, on(17))
        assertEquals(WeekMarkState.Scheduled, on(18))
    }

    @Test
    fun `unscheduled days and days before the start are off, today is open until checked in`() {
        val wednesdays = habit(mask = DaysMask.of(listOf(WEDNESDAY, THURSDAY)), start = LocalDate.of(2026, 12, 10))
        val days = grid(wednesdays).flatten().filterNotNull()
        assertEquals(WeekMarkState.Off, days[2].state) // Thu 3 Dec: before the start
        assertEquals(WeekMarkState.Off, days[13].state) // Mon 14 Dec: not a habit day
        assertEquals(WeekMarkState.Missed, days[15].state) // Wed 16 Dec
        assertEquals(WeekMarkState.Today, days[16].state) // Thu 17 Dec
    }

    @Test
    fun `months run from the start month to this month`() {
        val range = monthRange(habit(start = LocalDate.of(2026, 10, 20)), today)
        assertEquals(YearMonth.of(2026, 10), range.start)
        assertEquals(december, range.endInclusive)
        // A habit that starts later can still show this month.
        assertEquals(december, monthRange(habit(start = LocalDate.of(2027, 2, 1)), today).start)
    }
}
