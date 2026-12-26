package com.scamchickenwings.todoapp.ui.habit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitWeekTest {
    // Thursday
    private val today = LocalDate.of(2026, 12, 10)

    private fun habit(mask: Int = DaysMask.EVERY_DAY, start: LocalDate = LocalDate.of(2026, 1, 1)) =
        Habit(1, "Read", null, "book-open", "#FF5C93", mask, start, 1, false)

    private fun log(date: LocalDate, status: HabitLogStatus = HabitLogStatus.DONE, habitId: Long = 1) =
        HabitLog(habitId, date, status, 1, null, 0)

    @Test
    fun `week starts on the chosen day and holds today`() {
        assertEquals(LocalDate.of(2026, 12, 7), weekOf(today, MONDAY).first())
        assertEquals(LocalDate.of(2026, 12, 6), weekOf(today, SUNDAY).first())
        assertEquals(7, weekOf(today, MONDAY).size)
    }

    @Test
    fun `weekday chips start on the week start day`() {
        assertEquals(listOf(SUNDAY, MONDAY), weekdaysFrom(SUNDAY).take(2))
        assertEquals(DayOfWeek.SATURDAY, weekdaysFrom(SUNDAY).last())
        assertEquals(DayOfWeek.entries, weekdaysFrom(MONDAY))
    }

    @Test
    fun `marks show done, missed, today and later days`() {
        val week = weekOf(today, MONDAY)
        val logs = listOf(log(week[0]), log(week[2], HabitLogStatus.SKIPPED), log(week[1], habitId = 2))
        val states = weekMarks(habit(), logs, week, today).map { it.state }
        assertEquals(
            listOf(
                WeekMarkState.Done, WeekMarkState.Missed, WeekMarkState.Skipped, WeekMarkState.Today,
                WeekMarkState.Scheduled, WeekMarkState.Scheduled, WeekMarkState.Scheduled,
            ),
            states,
        )
    }

    @Test
    fun `days off and days before the start are off`() {
        val week = weekOf(today, MONDAY)
        val mask = DaysMask.of(listOf(MONDAY, WEDNESDAY, FRIDAY))
        val states = weekMarks(habit(mask, start = week[2]), emptyList(), week, today).map { it.state }
        assertEquals(WeekMarkState.Off, states[0]) // before the start
        assertEquals(WeekMarkState.Off, states[1]) // Tuesday not chosen
        assertEquals(WeekMarkState.Missed, states[2])
        assertEquals(WeekMarkState.Off, states[3]) // today, Thursday not chosen
        assertEquals(WeekMarkState.Scheduled, states[4])
    }

    @Test
    fun `days before a schedule change keep the days they had`() {
        // Mon/Wed/Fri until Tuesday, every day from Wednesday: Tuesday stays off, Thursday is due.
        val week = weekOf(today, MONDAY)
        val mask = DaysMask.of(listOf(MONDAY, WEDNESDAY, FRIDAY))
        val history = ScheduleResolver(
            listOf(HabitSchedule(1, LocalDate.of(2026, 1, 1), mask, 1), HabitSchedule(1, week[2], DaysMask.EVERY_DAY, 1)),
        )
        val states = weekMarks(habit(), emptyList(), week, today, history).map { it.state }
        assertEquals(WeekMarkState.Missed, states[0])
        assertEquals(WeekMarkState.Off, states[1])
        assertEquals(WeekMarkState.Missed, states[2])
        assertEquals(WeekMarkState.Today, states[3])
    }

    @Test
    fun `stamp follows today's log and schedule`() {
        assertEquals(StampState.Due, stampState(habit(), null, today))
        assertEquals(StampState.Done, stampState(habit(), log(today), today))
        assertEquals(StampState.Skipped, stampState(habit(), log(today, HabitLogStatus.SKIPPED), today))
        val notThursday = DaysMask.EVERY_DAY and DaysMask.bitOf(DayOfWeek.THURSDAY).inv()
        assertEquals(StampState.NotToday, stampState(habit(notThursday), null, today))
        assertEquals(StampState.NotToday, stampState(habit(start = today.plusDays(1)), null, today))
    }

    @Test
    fun `below the target today is a partial stamp, and a past day below it is missed`() {
        val water = Habit(1, "Water", null, "droplets", "#3FA9F5", DaysMask.EVERY_DAY, LocalDate.of(2026, 1, 1), 8, false)
        val yesterday = today.minusDays(1)
        assertEquals(StampState.Partial, stampState(water, HabitLog(1, today, HabitLogStatus.DONE, 5, null, 0), today))
        assertEquals(StampState.Done, stampState(water, HabitLog(1, today, HabitLogStatus.DONE, 8, null, 0), today))

        val marks = weekMarks(
            water,
            listOf(HabitLog(1, yesterday, HabitLogStatus.DONE, 5, null, 0), HabitLog(1, today, HabitLogStatus.DONE, 3, null, 0)),
            listOf(yesterday, today),
            today,
        )
        assertEquals(listOf(WeekMarkState.Missed, WeekMarkState.Today), marks.map { it.state })
    }
}
