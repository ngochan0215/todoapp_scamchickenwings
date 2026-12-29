package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.LocalDate
import java.time.LocalTime

/**
 * G08: one repeating event of a habit. The event keeps the days and times the habit had while it ran,
 * so when they change this one ends and another starts, and earlier days stay as they were.
 */
data class HabitSeries(
    val title: String,
    /** The first day it happens. */
    val start: LocalDate,
    /** The last day it may happen; null while it goes on. */
    val until: LocalDate? = null,
    val daysMask: Int,
    val time: LocalTime,
    val endTime: LocalTime? = null,
) {
    /** Days of [breaks] (G03) are left out of the event. */
    fun toCalendarEvent(breaks: List<HabitBreak>): CalendarEvent {
        val daysOff = breaks
            .flatMap { rest ->
                generateSequence(maxOf(rest.start, start)) { it.plusDays(1) }
                    .takeWhile { it <= rest.end && (until == null || it <= until) }
            }
            .filter { DaysMask.contains(daysMask, it.dayOfWeek) }
            .distinct()
            .sorted()
        return CalendarEvent(title, start, time, endTime, CalendarRepeat(daysMask, until, daysOff))
    }

    private fun sameTimes(other: HabitSeries) =
        daysMask == other.daysMask && time == other.time && endTime == other.endTime

    companion object {
        /**
         * The event [habit] should have from [today] on; null without a time, or when it is archived.
         * Days before connecting are left out, as todos done before it are.
         */
        fun of(habit: Habit, today: LocalDate): HabitSeries? {
            val time = habit.startTime ?: return null
            if (habit.isArchived) return null
            val first = generateSequence(maxOf(today, habit.startDate)) { it.plusDays(1) }
                .take(7)
                .firstOrNull { DaysMask.contains(habit.daysMask, it.dayOfWeek) } ?: return null
            return HabitSeries(habit.name, first, null, habit.daysMask, time, habit.endTime)
        }

        /** What becomes of the [running] event of [habit], which is null once it is deleted. */
        fun plan(running: HabitSeries?, habit: Habit?, today: LocalDate): SeriesPlan {
            val wanted = habit?.let { of(it, today) }
            return when {
                running == null -> SeriesPlan(next = wanted)
                // It has not happened yet, so nothing of it is worth keeping.
                running.start >= today -> SeriesPlan(running = wanted)
                wanted != null && wanted.sameTimes(running) && habit.startDate <= today ->
                    SeriesPlan(running = running.copy(title = wanted.title))
                else -> SeriesPlan(running = running.copy(until = today.minusDays(1)), next = wanted)
            }
        }
    }
}

/** [running] replaces the event there is, or removes it when null; [next] is a new event beside it. */
data class SeriesPlan(val running: HabitSeries? = null, val next: HabitSeries? = null)
