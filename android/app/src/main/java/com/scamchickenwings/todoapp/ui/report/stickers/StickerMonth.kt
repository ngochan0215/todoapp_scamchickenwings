package com.scamchickenwings.todoapp.ui.report.stickers

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.ui.habit.WeekMarkState
import com.scamchickenwings.todoapp.ui.habit.monthWeeks
import com.scamchickenwings.todoapp.ui.habit.scheduleOf
import com.scamchickenwings.todoapp.ui.habit.weekMarks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// What the sticker page (S12: G09, E08) shows. Pure functions, unit-tested.

/** One day of the page. Days are judged like S07's calendar, by the schedule each habit had that day. */
data class StickerDay(
    val date: LocalDate,
    /** Habits completed that day, in display order: one sticker each. */
    val stickers: List<Habit>,
    val skipped: List<Habit>,
    /** Habits due that day and not skipped, the completed ones included. */
    val due: Int,
) {
    val done: Int get() = stickers.size
}

/**
 * [month] as rows of 7 days starting on [weekStart]. An archived habit keeps the stickers it earned but
 * is never due, because the days after it was archived are not missed days.
 */
fun stickerMonth(
    habits: List<Habit>,
    logs: List<HabitLog>,
    schedules: Map<Long, ScheduleResolver>,
    month: YearMonth,
    today: LocalDate,
    weekStart: DayOfWeek,
): List<List<StickerDay?>> {
    val dates = List(month.lengthOfMonth()) { month.atDay(it + 1) }
    val marks = habits.map { habit -> habit to weekMarks(habit, logs, dates, today, scheduleOf(habit, schedules)) }
    val days = dates.mapIndexed { index, date ->
        fun having(state: WeekMarkState) = marks.filter { (_, days) -> days[index].state == state }.map { it.first }
        val open = OPEN_STATES.flatMap(::having).count { !it.isArchived }
        val done = having(WeekMarkState.Done)
        StickerDay(date, done, having(WeekMarkState.Skipped), due = done.size + open)
    }.associateBy { it.date }
    return monthWeeks(month, weekStart).map { week -> week.map { date -> date?.let(days::getValue) } }
}

private val OPEN_STATES = listOf(WeekMarkState.Missed, WeekMarkState.Today, WeekMarkState.Scheduled)

/** The months the page can show: from the first habit's start month to this month. */
fun stickerMonths(habits: List<Habit>, today: LocalDate): ClosedRange<YearMonth> {
    val current = YearMonth.from(today)
    val first = habits.minOfOrNull { YearMonth.from(it.startDate) } ?: current
    return minOf(first, current)..current
}
