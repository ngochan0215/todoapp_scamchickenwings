package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import java.time.LocalDate

/** One milestone sticker of a habit (G10): [days] completed in a row. */
data class Milestone(
    val days: Int,
    val earned: Boolean,
    /** Completed days still needed, counted from the current streak; 0 once earned. */
    val daysLeft: Int,
)

/**
 * G10: earned by the best streak, not the current one, so a broken streak does not take a sticker away.
 * Nothing is stored: undoing the check-in that reached a milestone takes it back.
 */
object Milestones {
    val DAYS = listOf(7, 30, 100)

    fun of(currentStreak: Int, bestStreak: Int): List<Milestone> = DAYS.map { days ->
        val earned = bestStreak >= days
        Milestone(days, earned, daysLeft = if (earned) 0 else days - currentStreak)
    }
}

/** G11: what to say when a streak is broken: the best one so far, and the next day to start again. */
data class Comeback(val bestStreak: Int, val startAgainOn: LocalDate) {
    companion object {
        /**
         * Null while a streak is running, or when [habit] was never completed. [openToday]: today is a
         * habit day that can still be completed; otherwise it is the next day of the current schedule.
         */
        fun of(habit: Habit, currentStreak: Int, bestStreak: Int, today: LocalDate, openToday: Boolean): Comeback? {
            if (currentStreak > 0 || bestStreak == 0) return null
            val day = if (openToday) today else nextHabitDay(habit, today) ?: return null
            return Comeback(bestStreak, day)
        }

        private fun nextHabitDay(habit: Habit, today: LocalDate): LocalDate? {
            val from = maxOf(today.plusDays(1), habit.startDate)
            return List(7) { from.plusDays(it.toLong()) }.firstOrNull { DaysMask.contains(habit.daysMask, it.dayOfWeek) }
        }
    }
}
