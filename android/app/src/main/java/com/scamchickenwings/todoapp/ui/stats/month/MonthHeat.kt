package com.scamchickenwings.todoapp.ui.stats.month

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.stats.Completion
import com.scamchickenwings.todoapp.domain.stats.DayResult
import com.scamchickenwings.todoapp.domain.stats.HabitHistory
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import com.scamchickenwings.todoapp.ui.habit.monthWeeks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// What the monthly heatmap (S12, E08) shows. Pure functions, unit-tested.

/** One day: how many of the habits due were done. Days after today are 0 of 0. */
data class HeatDay(val date: LocalDate, val completion: Completion) {
    val allDone: Boolean get() = completion.due > 0 && completion.done == completion.due
}

/** One habit on the chosen day; never [DayResult.UNSCHEDULED]. */
data class HeatHabit(val habit: Habit, val result: DayResult)

/** [month] as rows of seven days from [weekStart]; null for the slots before and after it. */
fun heatWeeks(
    histories: Collection<HabitHistory>,
    month: YearMonth,
    weekStart: DayOfWeek,
    today: LocalDate,
): List<List<HeatDay?>> {
    val all = histories.toList()
    return monthWeeks(month, weekStart).map { week ->
        week.map { date -> date?.let { HeatDay(it, WeeklyStats.rate(all, listOf(it), today)) } }
    }
}

/** The habits that were on on [date], in display order. */
fun heatHabits(histories: Map<Habit, HabitHistory>, date: LocalDate): List<HeatHabit> =
    histories.mapNotNull { (habit, history) ->
        history.resultOn(date).takeIf { it != DayResult.UNSCHEDULED }?.let { HeatHabit(habit, it) }
    }

/** The first month with a habit in it, or this month. */
fun firstMonth(habits: Collection<Habit>, today: LocalDate): YearMonth =
    YearMonth.from(minOf(habits.minOfOrNull { it.startDate } ?: today, today))
