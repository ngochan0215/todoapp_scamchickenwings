package com.scamchickenwings.todoapp.ui.report.stickers

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class StickerMonthTest {
    private val december = YearMonth.of(2026, 12)

    // Thursday 17 December 2026
    private val today = december.atDay(17)

    private fun habit(
        id: Long,
        mask: Int = DaysMask.EVERY_DAY,
        start: LocalDate = december.atDay(1),
        target: Int = 1,
        archived: Boolean = false,
    ) = Habit(id, "Habit $id", null, "star", "#FF5C93", mask, start, target, archived)

    private fun log(habitId: Long, day: Int, count: Int = 1, status: HabitLogStatus = HabitLogStatus.DONE) =
        HabitLog(habitId, december.atDay(day), status, count, null, 0)

    private fun days(habits: List<Habit>, logs: List<HabitLog>, schedules: List<HabitSchedule> = emptyList()) =
        stickerMonth(habits, logs, ScheduleResolver.byHabit(schedules), december, today, DayOfWeek.MONDAY)
            .flatten().filterNotNull()

    private fun List<StickerDay>.on(day: Int) = this[day - 1]
    private fun StickerDay.ids() = stickers.map { it.id }

    @Test
    fun `a day holds one sticker per completed habit, in display order`() {
        val days = days(listOf(habit(2), habit(1)), listOf(log(1, 3), log(2, 3), log(1, 4)))
        assertEquals(31, days.size)
        assertEquals(listOf(2L, 1L), days.on(3).ids())
        assertEquals(listOf(1L), days.on(4).ids())
        assertEquals(2, days.on(4).due)
        assertEquals(0, days.on(5).done)
        assertEquals(2, days.on(5).due)
    }

    @Test
    fun `fewer check-ins than the target give no sticker`() {
        val days = days(listOf(habit(1, target = 8)), listOf(log(1, 3, count = 5), log(1, 4, count = 8)))
        assertEquals(0, days.on(3).done)
        assertEquals(1, days.on(4).done)
    }

    @Test
    fun `a skipped habit is not due and gives no sticker`() {
        val day = days(listOf(habit(1), habit(2)), listOf(log(1, 3), log(2, 3, 0, HabitLogStatus.SKIPPED))).on(3)
        assertEquals(listOf(1L), day.ids())
        assertEquals(1, day.due)
        assertEquals(listOf(2L), day.skipped.map { it.id })
    }

    @Test
    fun `days off and days before the start are not due`() {
        val days = days(listOf(habit(1, DaysMask.of(listOf(DayOfWeek.WEDNESDAY)), start = december.atDay(8))), emptyList())
        assertEquals(0, days.on(2).due) // Wednesday before the start
        assertEquals(1, days.on(9).due)
        assertEquals(0, days.on(10).due)
    }

    @Test
    fun `old days keep the target they had`() {
        val schedules = listOf(
            HabitSchedule(1, december.atDay(1), DaysMask.EVERY_DAY, 3),
            HabitSchedule(1, december.atDay(10), DaysMask.EVERY_DAY, 8),
        )
        val days = days(listOf(habit(1, target = 8)), listOf(log(1, 3, 3), log(1, 12, 3)), schedules)
        assertEquals(1, days.on(3).done)
        assertEquals(0, days.on(12).done)
    }

    @Test
    fun `an archived habit keeps its stickers but is never missed`() {
        val days = days(listOf(habit(1), habit(2, archived = true)), listOf(log(2, 3)))
        assertEquals(listOf(2L), days.on(3).ids())
        assertEquals(2, days.on(3).due)
        assertEquals(1, days.on(4).due)
    }

    @Test
    fun `the page goes back to the first habit's month and never ahead`() {
        val habits = listOf(habit(1), habit(2, start = LocalDate.of(2026, 10, 20)))
        assertEquals(YearMonth.of(2026, 10)..december, stickerMonths(habits, today))
        assertEquals(december..december, stickerMonths(listOf(habit(1, start = LocalDate.of(2027, 1, 5))), today))
    }
}
