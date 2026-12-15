package com.scamchickenwings.todoapp.domain.stats

import java.time.LocalDate

/**
 * Streaks of one habit (section 4, A09 and A10). Completed scheduled days add 1, skipped and unscheduled
 * days are passed over, and a scheduled day that was not completed ends the streak. Today never ends it,
 * because today is not over yet; it adds 1 once completed.
 */
object StreakCalculator {

    /** Completed days in a row, counted back from [today] to the start date. */
    fun current(history: HabitHistory, today: LocalDate): Int {
        var streak = 0
        var day = today
        while (day >= history.startDate) {
            when (history.resultOn(day)) {
                DayResult.COMPLETED -> streak++
                DayResult.NOT_COMPLETED -> if (day != today) return streak
                DayResult.SKIPPED, DayResult.UNSCHEDULED -> Unit
            }
            day = day.minusDays(1)
        }
        return streak
    }

    /** The longest streak between the start date and [today]. */
    fun best(history: HabitHistory, today: LocalDate): Int {
        var best = 0
        var run = 0
        var day = history.startDate
        while (day <= today) {
            when (history.resultOn(day)) {
                DayResult.COMPLETED -> {
                    run++
                    best = maxOf(best, run)
                }
                DayResult.NOT_COMPLETED -> if (day != today) run = 0
                DayResult.SKIPPED, DayResult.UNSCHEDULED -> Unit
            }
            day = day.plusDays(1)
        }
        return best
    }
}
