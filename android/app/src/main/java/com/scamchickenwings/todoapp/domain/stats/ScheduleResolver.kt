package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.LocalDate

/**
 * The schedule of one habit on any date (section 2a): the row with the latest effectiveFrom that is ≤ the date.
 * Past days keep the schedule they had, so editing a habit's days does not change its old statistics.
 */
class ScheduleResolver(schedules: List<HabitSchedule>) {
    private val rows = schedules.sortedBy { it.effectiveFrom }

    init {
        require(rows.distinctBy { it.habitId }.size <= 1) { "schedules of one habit only" }
    }

    /** The schedule in effect on [date], or null before the first row. */
    fun on(date: LocalDate): HabitSchedule? {
        var low = 0
        var high = rows.lastIndex
        var found: HabitSchedule? = null
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (rows[mid].effectiveFrom <= date) {
                found = rows[mid]
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /** [date]'s weekday is one of the days of the schedule in effect on [date]. */
    fun isScheduled(date: LocalDate): Boolean =
        on(date)?.let { DaysMask.contains(it.daysMask, date.dayOfWeek) } ?: false

    companion object {
        /** One resolver per habit, from the rows of many habits loaded in one query. */
        fun byHabit(schedules: List<HabitSchedule>): Map<Long, ScheduleResolver> =
            schedules.groupBy { it.habitId }.mapValues { ScheduleResolver(it.value) }
    }
}
