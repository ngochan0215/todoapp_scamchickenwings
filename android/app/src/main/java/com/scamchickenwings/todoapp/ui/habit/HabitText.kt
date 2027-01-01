package com.scamchickenwings.todoapp.ui.habit

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val WEEKDAYS = DaysMask.of(DayOfWeek.entries.take(5))
private val WEEKEND = DaysMask.of(listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))

/**
 * "Every day", "Mon–Fri" or "Mon, Wed, Fri", then the target when it is more than one ("8 a day" on
 * cards, "8 times a day" when not [short]), then "Starts …" while the start date is ahead.
 */
@Composable
fun scheduleText(habit: Habit, today: LocalDate, short: Boolean = true): String {
    val days = daysText(habit.daysMask)
    val target = when {
        habit.targetCount <= 1 -> null
        short -> pluralStringResource(R.plurals.schedule_n_a_day, habit.targetCount, habit.targetCount)
        else -> pluralStringResource(R.plurals.schedule_times_a_day, habit.targetCount, habit.targetCount)
    }
    val start = if (habit.startDate > today) stringResource(R.string.schedule_starts, formatDate(habit.startDate)) else null
    return listOfNotNull(days, target, start).joinToString(" · ")
}

/** "Every day", "Mon–Fri", "Sat and Sun" or "Mon, Wed, Fri". */
@Composable
fun daysText(mask: Int): String {
    val weekdays = stringArrayResource(R.array.weekday_short)
    return when (mask) {
        DaysMask.EVERY_DAY -> stringResource(R.string.schedule_every_day)
        WEEKDAYS -> stringResource(R.string.schedule_weekdays)
        WEEKEND -> stringResource(R.string.schedule_weekends)
        else -> DaysMask.toDays(mask).joinToString(", ") { weekdays[it.value - 1] }
    }
}

/** A date as people read it, in the app's language, e.g. "Dec 14, 2026". */
@Composable
fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()))

/** The message for a failed check-in or undo (S03, S07). */
val HabitError?.checkInMessage: Int
    get() = when (this) {
        HabitError.NOT_TODAY -> R.string.habit_error_not_today
        HabitError.NOT_SCHEDULED, HabitError.NOT_STARTED -> R.string.habit_error_not_scheduled
        HabitError.NOT_FOUND -> R.string.habit_error_not_found
        HabitError.NOTE_TOO_LONG -> R.string.habit_error_note_too_long
        else -> R.string.error_generic
    }

/** "07:40", or "7:40 AM" when the phone uses 12-hour time. [epochMs] is a log's `logged_at`. */
@Composable
fun formatTime(epochMs: Long): String =
    formatTime(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime())

/** "17:00", or "5:00 PM" when the phone uses 12-hour time. */
@Composable
fun formatTime(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, currentLocale()))
}

/** The app's language, read so the screen recomposes when it changes. */
@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** "25 Dec, 14:05" in the app's language and the phone's 12 or 24 hour setting. */
@Composable
fun formatMoment(millis: Long): String {
    val locale = currentLocale()
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "dMMMHHmm" else "dMMMhmm"
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, locale))
}
