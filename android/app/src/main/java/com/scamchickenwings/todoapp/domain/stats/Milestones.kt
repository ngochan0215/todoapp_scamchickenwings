package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitBreak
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
        fun of(habit: Habit, currentStreak: Int, bestStreak: Int, today: LocalDate, openToday: Boolean, rest: HabitBreak? = null): Comeback? {
            if (currentStreak > 0 || bestStreak == 0) return null
            val day = if (openToday) today else nextHabitDay(habit, today, rest) ?: return null
            return Comeback(bestStreak, day)
        }

        /** Not in [rest], the break under way or ahead (G03). */
        private fun nextHabitDay(habit: Habit, today: LocalDate, rest: HabitBreak?): LocalDate? {
            val from = maxOf(today.plusDays(1), habit.startDate)
            return generateSequence(from) { it.plusDays(1) }.filterNot { rest != null && it in rest }.take(7).firstOrNull { DaysMask.contains(habit.daysMask, it.dayOfWeek) }
        }
    }
}
