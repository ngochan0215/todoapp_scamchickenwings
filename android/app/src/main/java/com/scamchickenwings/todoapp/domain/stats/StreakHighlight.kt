package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.domain.model.Habit
import java.time.LocalDate

/** C07: the habit with the longest streak running now, for the Today screen. */
data class StreakHighlight(
    val habit: Habit,
    val days: Int,
    /** Today is one of its habit days and not completed yet, so the streak ends tonight without it. */
    val openToday: Boolean,
) {
    companion object {
        /** Shorter streaks are not worth a line of their own. */
        const val MIN_DAYS = 3

        /** Equal streaks go to the first in [histories]. Null while none has reached [MIN_DAYS]. */
        fun of(histories: Map<Habit, HabitHistory>, today: LocalDate): StreakHighlight? {
            val (habit, days) = histories
                .map { (habit, history) -> habit to StreakCalculator.current(history, today) }
                .maxByOrNull { it.second } ?: return null
            if (days < MIN_DAYS) return null
            return StreakHighlight(habit, days, histories.getValue(habit).resultOn(today) == DayResult.NOT_COMPLETED)
        }
    }
}
