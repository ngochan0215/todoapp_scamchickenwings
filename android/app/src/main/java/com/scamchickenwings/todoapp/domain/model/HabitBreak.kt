package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.time.LunarCalendar
import java.time.LocalDate

/**
 * G03: days off for every habit, [start] and [end] included, such as Tết. Like a skipped day (A13), a
 * day off neither breaks nor adds to a streak and is not counted in the weekly rate.
 */
data class HabitBreak(val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date in start..end

    /**
     * [today] is given for a new break. A day that is over cannot be taken off afterwards, as it
     * cannot be checked in: a break starts today at the earliest, unless it is the [saved] one.
     */
    fun validate(today: LocalDate, saved: HabitBreak? = null): Set<BreakError> = buildSet {
        if (start < today && start != saved?.start) add(BreakError.START_IN_PAST)
        if (end < start) add(BreakError.END_BEFORE_START) else if (end < today) add(BreakError.END_IN_PAST)
        if (start.plusDays(MAX_DAYS - 1L) < end) add(BreakError.TOO_LONG)
    }

    companion object {
        /** A longer pause is what archiving a habit (A12) is for. */
        const val MAX_DAYS = 90
    }
}

enum class BreakError { START_IN_PAST, END_BEFORE_START, END_IN_PAST, TOO_LONG }

/** Thrown by HabitBreakRepository; nothing has been saved. */
class BreakRuleException(val errors: Set<BreakError>) : Exception("Break rules broken: $errors")

/** The Tết days the break screen offers: New Year's Eve to the 5th of the first lunar month. */
object TetHoliday {
    private const val LAST_DAY = 5L

    /** The next one, or the rest of the one [today] falls in. */
    fun next(today: LocalDate): HabitBreak =
        generateSequence(today.year) { it + 1 }
            .map(::newYear)
            .first { today < it.plusDays(LAST_DAY) }
            .let { HabitBreak(maxOf(today, it.minusDays(1)), it.plusDays(LAST_DAY - 1)) }

    /** The first day of the lunar year; always between 20 January and 21 February. */
    private fun newYear(year: Int): LocalDate =
        generateSequence(LocalDate.of(year, 1, 20)) { it.plusDays(1) }
            .first { date -> LunarCalendar.fromSolar(date).let { it.isNewMoon && it.month == 1 && !it.isLeapMonth } }
}
