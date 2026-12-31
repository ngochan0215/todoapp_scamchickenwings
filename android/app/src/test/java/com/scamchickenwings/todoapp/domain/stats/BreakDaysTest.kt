package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.BreakError
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.model.TetHoliday
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** G03. */
class BreakDaysTest {
    private fun habit(mask: Int = DaysMask.EVERY_DAY, target: Int = 1) =
        Habit(1, "Read", null, "star", "#FF5C93", mask, dec(1), target, isArchived = false)

    private fun withBreak(
        rest: HabitBreak,
        logs: List<HabitLog> = emptyList(),
        schedules: List<HabitSchedule> = listOf(schedule(dec(1))),
        habit: Habit = habit(),
        today: LocalDate = dec(14),
    ) = withBreakDays(logs, listOf(rest), listOf(habit), schedules, dec(1), dec(31), today)

    private fun List<HabitLog>.skippedDays() = filter { it.status == HabitLogStatus.SKIPPED }.map { it.date.dayOfMonth }.sorted()

    @Test fun `a break neither breaks the streak nor counts in the rate`() {
        val logs = (1..8).map { done(dec(it)) } + (12..14).map { done(dec(it)) }
        val filled = withBreak(HabitBreak(dec(9), dec(11)), logs)
        val history = HabitHistory(dec(1), listOf(schedule(dec(1))), filled)
        assertEquals(11, StreakCalculator.current(history, dec(14)))
        assertEquals(100, WeeklyStats.rate(listOf(history), (1..14).map(::dec), dec(14)).percent)
    }

    @Test fun `only habit days in the range are days off`() {
        val monWedFri = listOf(schedule(dec(1), MON_WED_FRI))
        assertEquals(listOf(7, 9, 11), withBreak(HabitBreak(dec(7), dec(13)), schedules = monWedFri).skippedDays())
        // Judged by the schedule each day had.
        val changed = listOf(schedule(dec(1), MON_WED_FRI), schedule(dec(9)))
        assertEquals(listOf(7, 9, 10), withBreak(HabitBreak(dec(7), dec(10)), schedules = changed).skippedDays())
        assertEquals(emptyList<Int>(), withBreak(HabitBreak(dec(7), dec(8)), schedules = emptyList()).skippedDays())
    }

    @Test fun `what was done in a break still counts`() {
        val target = habit(target = 3)
        val schedules = listOf(schedule(dec(1), target = 3))
        val logs = listOf(done(dec(12), 3), done(dec(13), 1), done(dec(14), 1))
        val filled = withBreak(HabitBreak(dec(12), dec(15)), logs, schedules, target)
        // The 13th was left unfinished; today can still be finished.
        assertEquals(listOf(13, 15), filled.skippedDays())
        assertEquals(3, filled.single { it.date == dec(12) }.count)
        assertEquals(1, filled.single { it.date == dec(14) }.count)
    }

    @Test fun `the rules for a break`() {
        val today = dec(14)
        assertEquals(emptySet<BreakError>(), HabitBreak(today, today).validate(today))
        assertEquals(setOf(BreakError.START_IN_PAST), HabitBreak(dec(13), today).validate(today))
        assertEquals(setOf(BreakError.END_BEFORE_START), HabitBreak(dec(16), dec(15)).validate(today))
        assertEquals(emptySet<BreakError>(), HabitBreak(today, today.plusDays(89)).validate(today))
        assertEquals(setOf(BreakError.TOO_LONG), HabitBreak(today, today.plusDays(90)).validate(today))
        val saved = HabitBreak(dec(10), dec(20))
        assertEquals(emptySet<BreakError>(), HabitBreak(dec(10), dec(14)).validate(today, saved))
        assertEquals(setOf(BreakError.END_IN_PAST), HabitBreak(dec(10), dec(13)).validate(today, saved))
    }

    @Test fun `Tet is New Year's Eve to the fifth day`() {
        // The first days of the lunar years are 17 February 2026, 6 February 2027 and 26 January 2028.
        assertEquals(HabitBreak(LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 10)), TetHoliday.next(dec(29)))
        assertEquals(HabitBreak(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 10)), TetHoliday.next(LocalDate.of(2027, 2, 8)))
        assertEquals(HabitBreak(LocalDate.of(2028, 1, 25), LocalDate.of(2028, 1, 30)), TetHoliday.next(LocalDate.of(2027, 2, 11)))
        assertEquals(LocalDate.of(2026, 2, 16), TetHoliday.next(LocalDate.of(2026, 1, 1)).start)
    }
}
