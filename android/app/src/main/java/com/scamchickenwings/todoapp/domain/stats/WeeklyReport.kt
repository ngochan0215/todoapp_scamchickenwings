package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.LocalDate

/** One habit in the weekly report: its week, and its streaks as of today (E05). */
data class HabitReport(
    val habit: Habit,
    val week: Completion,
    val currentStreak: Int,
    val bestStreak: Int,
)

/** The habit half of S05 for one week. Todos are counted by the database (E04). */
data class WeeklyReport(
    val week: Week,
    /** E02 */
    val total: Completion,
    /** E03 */
    val days: List<DayCompletion>,
    /** In display order. */
    val habits: List<HabitReport>,
) {
    /**
     * E07: the highest weekly rate. Equal rates go to more completed days, then to the longer current
     * streak, then to the first in the list. Null while nothing was completed that week.
     */
    val best: HabitReport? = habits
        .filter { it.week.done > 0 }
        // Cross-multiplied, so 2 of 3 and 4 of 6 are equal without rounding.
        .maxWithOrNull(
            Comparator<HabitReport> { a, b -> (a.week.done * b.week.due).compareTo(b.week.done * a.week.due) }
                .thenBy { it.week.done }
                .thenBy { it.currentStreak }
                .thenByDescending { habits.indexOf(it) },
        )

    companion object {
        /** [habits] are the ones not archived; [schedules] and [logs] may hold other habits' rows. */
        fun of(
            habits: List<Habit>,
            schedules: List<HabitSchedule>,
            logs: List<HabitLog>,
            week: Week,
            today: LocalDate,
        ): WeeklyReport {
            val histories = historiesOf(habits, schedules, logs)
            val all = histories.values.toList()
            return WeeklyReport(
                week = week,
                total = WeeklyStats.rate(all, week, today),
                days = WeeklyStats.perDay(all, week, today),
                habits = histories.map { (habit, history) ->
                    HabitReport(
                        habit = habit,
                        week = WeeklyStats.rate(listOf(history), week, today),
                        currentStreak = StreakCalculator.current(history, today),
                        bestStreak = StreakCalculator.best(history, today),
                    )
                },
            )
        }
    }
}

/** Each habit's history, in the order of [habits]. */
fun historiesOf(
    habits: List<Habit>,
    schedules: List<HabitSchedule>,
    logs: List<HabitLog>,
): Map<Habit, HabitHistory> {
    val schedulesByHabit = schedules.groupBy { it.habitId }
    val logsByHabit = logs.groupBy { it.habitId }
    return habits.associateWith {
        HabitHistory(it.startDate, schedulesByHabit[it.id].orEmpty(), logsByHabit[it.id].orEmpty())
    }
}
