package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeeklyReportTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val thursday = monday.plusDays(3)
    private val thisWeek = WeeklyStats.weekOf(thursday, DayOfWeek.MONDAY)
    private val lastWeek = WeeklyStats.weekOf(thursday.minusWeeks(1), DayOfWeek.MONDAY)

    @Test fun `days after today are not due`() {
        val report = report(listOf(habit(1)), done(1, monday, thursday))
        assertEquals(Completion(2, 4), report.total)
        assertEquals(listOf(1, 1, 1, 1, 0, 0, 0), report.days.map { it.completion.due })
    }

    @Test fun `last week is a full week and keeps today's streaks`() {
        val logs = List(10) { done(1, thursday.minusDays(it.toLong())) }.flatten()
        val report = report(listOf(habit(1)), logs, lastWeek)
        // 14 to 17 December and the six days before: Tuesday 8 on.
        assertEquals(Completion(6, 7), report.total)
        assertEquals(10, report.habits.single().currentStreak)
    }

    @Test fun `a habit that started this week has no rate last week`() {
        val report = report(listOf(habit(1, start = monday)), done(1, monday), lastWeek)
        assertNull(report.total.percent)
        assertNull(report.best)
    }

    @Test fun `the best habit has the highest rate, not the most check-ins`() {
        val onceAWeek = habit(2, days = DaysMask.of(listOf(DayOfWeek.MONDAY)))
        val report = report(listOf(habit(1), onceAWeek), done(1, monday, monday.plusDays(1)) + done(2, monday))
        assertEquals(2L, report.best?.habit?.id)
    }

    @Test fun `equal rates go to more days, then the longer streak, then the first`() {
        val monOnly = habit(1, days = DaysMask.of(listOf(DayOfWeek.MONDAY)))
        val everyDay = List(4) { monday.plusDays(it.toLong()) }.toTypedArray()
        assertEquals(2L, report(listOf(monOnly, habit(2)), done(1, monday) + done(2, *everyDay)).best?.habit?.id)

        val longer = done(3, *everyDay) + done(3, monday.minusDays(1))
        assertEquals(3L, report(listOf(habit(2), habit(3)), done(2, *everyDay) + longer).best?.habit?.id)

        assertEquals(2L, report(listOf(habit(2), habit(3)), done(2, *everyDay) + done(3, *everyDay)).best?.habit?.id)
    }

    @Test fun `nothing done has no best habit, and no habits has no rate`() {
        assertNull(report(listOf(habit(1)), emptyList()).best)
        val none = report(emptyList(), emptyList())
        assertNull(none.total.percent)
        assertEquals(7, none.days.size)
    }

    private fun report(habits: List<Habit>, logs: List<HabitLog>, week: Week = thisWeek) = WeeklyReport.of(
        habits,
        habits.map { HabitSchedule(it.id, it.startDate, it.daysMask, it.targetCount) },
        logs,
        week,
        thursday,
    )

    private fun habit(id: Long, start: LocalDate = monday.minusDays(30), days: Int = DaysMask.EVERY_DAY) =
        Habit(id, "Habit $id", null, "star", "#FF5C93", days, start, 1, false)

    private fun done(id: Long, vararg dates: LocalDate) =
        dates.map { HabitLog(habitId = id, date = it, status = HabitLogStatus.DONE, count = 1, note = null, loggedAt = 0) }
}
