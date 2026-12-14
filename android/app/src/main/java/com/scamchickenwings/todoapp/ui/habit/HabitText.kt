package com.scamchickenwings.todoapp.ui.habit

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val WEEKDAYS = DaysMask.of(DayOfWeek.entries.take(5))
private val WEEKEND = DaysMask.of(listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))

/** "Every day", "Mon–Fri" or "Mon, Wed, Fri", then "Starts …" while the start date is ahead. */
@Composable
fun scheduleText(habit: Habit, today: LocalDate): String {
    val short = stringArrayResource(R.array.weekday_short)
    val days = when (habit.daysMask) {
        DaysMask.EVERY_DAY -> stringResource(R.string.schedule_every_day)
        WEEKDAYS -> stringResource(R.string.schedule_weekdays)
        WEEKEND -> stringResource(R.string.schedule_weekends)
        else -> DaysMask.toDays(habit.daysMask).joinToString(", ") { short[it.value - 1] }
    }
    if (habit.startDate <= today) return days
    return days + " · " + stringResource(R.string.schedule_starts, formatDate(habit.startDate))
}

/** A date as people read it, in the device's language, e.g. "Dec 14, 2026". */
fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** The message for a failed check-in or undo (S03, S07). */
val HabitError?.checkInMessage: Int
    get() = when (this) {
        HabitError.NOT_TODAY -> R.string.habit_error_not_today
        HabitError.NOT_SCHEDULED, HabitError.NOT_STARTED -> R.string.habit_error_not_scheduled
        HabitError.NOT_FOUND -> R.string.habit_error_not_found
        else -> R.string.error_generic
    }
