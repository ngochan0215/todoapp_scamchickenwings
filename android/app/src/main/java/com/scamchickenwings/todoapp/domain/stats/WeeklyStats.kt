package com.scamchickenwings.todoapp.domain.stats

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Seven days from [start]. */
data class Week(val start: LocalDate) {
    val end: LocalDate get() = start.plusDays(6)
    val days: List<LocalDate> get() = List(7) { start.plusDays(it.toLong()) }
}

/** Completed scheduled days out of the days that were due (scheduled and not skipped). */
data class Completion(val done: Int, val due: Int) {
    /** Rounded percent, or null when nothing was due: the screen shows "–" instead of dividing by 0. */
    val percent: Int? get() = if (due == 0) null else (done * 100.0 / due).roundToInt()

    operator fun plus(other: Completion) = Completion(done + other.done, due + other.due)

    companion object {
        val NONE = Completion(0, 0)
    }
}

data class DayCompletion(val date: LocalDate, val completion: Completion)

/**
 * Weekly completion (section 4, E01 to E03). Each day is judged by its own schedule, and only days from
 * the start date up to [today] count. Pass only habits that are not archived.
 */
object WeeklyStats {

    /** The week that holds [date], starting on [weekStart] (the week_start_day setting). */
    fun weekOf(date: LocalDate, weekStart: DayOfWeek): Week =
        Week(date.with(TemporalAdjusters.previousOrSame(weekStart)))

    /** The weekly rate of [habits] over [week] (E02). */
    fun rate(habits: List<HabitHistory>, week: Week, today: LocalDate): Completion = rate(habits, week.days, today)

    /** The same rate over any [days], such as a month (S07 "This month"). */
    fun rate(habits: List<HabitHistory>, days: List<LocalDate>, today: LocalDate): Completion =
        days.fold(Completion.NONE) { sum, date -> sum + completionOn(habits, date, today) }

    /** One value per day of [week], for the 7-day chart; days after [today] are 0 of 0. */
    fun perDay(habits: List<HabitHistory>, week: Week, today: LocalDate): List<DayCompletion> =
        week.days.map { date -> DayCompletion(date, completionOn(habits, date, today)) }

    private fun completionOn(habits: List<HabitHistory>, date: LocalDate, today: LocalDate): Completion {
        if (date > today) return Completion.NONE
        return habits.fold(Completion.NONE) { sum, habit ->
            sum + when (habit.resultOn(date)) {
                DayResult.COMPLETED -> Completion(1, 1)
                DayResult.NOT_COMPLETED -> Completion(0, 1)
                DayResult.SKIPPED, DayResult.UNSCHEDULED -> Completion.NONE
            }
        }
    }
}
