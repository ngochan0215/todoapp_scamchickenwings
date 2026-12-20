package com.scamchickenwings.todoapp.ui.habit

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * The month view on S07 (A11): one row per week starting on [weekStart], a null for each blank slot
 * before the 1st and after the last day. Day states are the same as the week marks on S03.
 */
fun monthGrid(
    habit: Habit,
    logs: List<HabitLog>,
    month: YearMonth,
    today: LocalDate,
    weekStart: DayOfWeek,
    schedule: ScheduleResolver = currentSchedule(habit),
): List<List<WeekDay?>> {
    val days = weekMarks(habit, logs, List(month.lengthOfMonth()) { month.atDay(it + 1) }, today, schedule)
        .associateBy { it.date }
    return monthWeeks(month, weekStart).map { week -> week.map { date -> date?.let(days::getValue) } }
}

/** [month] as rows of 7 days starting on [weekStart]; null for the slots before and after the month. */
fun monthWeeks(month: YearMonth, weekStart: DayOfWeek): List<List<LocalDate?>> {
    val lead = (month.atDay(1).dayOfWeek.value - weekStart.value + 7) % 7
    val slots: List<LocalDate?> = List(lead) { null } + List(month.lengthOfMonth()) { month.atDay(it + 1) }
    return slots.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

/** The months S07 can page through: from the habit's start month to this month. */
fun monthRange(habit: Habit, today: LocalDate): ClosedRange<YearMonth> {
    val current = YearMonth.from(today)
    return minOf(YearMonth.from(habit.startDate), current)..current
}
