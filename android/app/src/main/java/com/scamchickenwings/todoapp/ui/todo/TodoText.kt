package com.scamchickenwings.todoapp.ui.todo

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.components.DeadlineTone
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoSection
import com.scamchickenwings.todoapp.ui.todo.list.TodoSectionKey
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A deadline as the design writes it, "Thu 17 Dec", in the phone's language; with the year when it is not this year. */
@Composable
fun formatDueDate(date: LocalDate, today: LocalDate): String = formatDueDate(date, today, currentLocale())

/** The same outside composition, for snackbars. */
fun formatDueDate(date: LocalDate, today: LocalDate, locale: Locale): String {
    val skeleton = if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

/** "14:00", or "14:00 – 15:30" with an end time. */
@Composable
fun formatTimes(start: LocalTime, end: LocalTime?): String =
    if (end == null) formatTime(start) else stringResource(R.string.todo_time_range, formatTime(start), formatTime(end))

/** "Today, 14:00", "Today, 14:00 – 15:30", "Today", "Fri 18 Dec, 09:00" or "Fri 18 Dec". */
@Composable
fun formatDue(date: LocalDate, time: LocalTime?, today: LocalDate, end: LocalTime? = null): String = when {
    date == today && time != null -> stringResource(R.string.todo_due_today_at, formatTimes(time, end))
    date == today -> stringResource(R.string.todo_due_today)
    time != null -> stringResource(R.string.todo_due_on_at, formatDueDate(date, today), formatTimes(time, end))
    else -> formatDueDate(date, today)
}

/** A deadline written out in full, as on S10: "Wed 16 Dec, 23:59" or "Thu 17 Dec", without "Today". */
@Composable
fun formatDeadline(date: LocalDate, time: LocalTime?, today: LocalDate, end: LocalTime? = null): String =
    if (time == null) formatDueDate(date, today)
    else stringResource(R.string.todo_due_on_at, formatDueDate(date, today), formatTimes(time, end))

/** B08 */
val TodoPriority.label: Int
    get() = when (this) {
        TodoPriority.LOW -> R.string.todo_priority_low
        TodoPriority.MEDIUM -> R.string.todo_priority_medium
        TodoPriority.HIGH -> R.string.todo_priority_high
    }

/** After ticking a todo: "Water plants done", with the next date when it repeats (B13). */
fun Resources.todoDoneMessage(title: String, next: LocalDate?): String =
    if (next == null) getString(R.string.todo_marked_done, title)
    else getString(R.string.todo_marked_done_next, title, formatDueDate(next, LocalDate.now(), configuration.locales[0]))

/** The row's deadline tag (Figma "Deadline tag"), or null for an open todo with no deadline. */
@Composable
fun deadlineTag(item: TodoListItem, today: LocalDate): Pair<String, DeadlineTone>? {
    val due = item.todo.dueDate
    return when {
        item.status == TodoStatus.DONE && item.doneAt != null -> {
            val doneAt = item.doneAt
            val whenDone = if (item.showDoneDate) formatDueDate(doneAt.toLocalDate(), today) else formatTime(doneAt.toLocalTime())
            stringResource(R.string.todo_done_at, whenDone) to DeadlineTone.Done
        }
        due == null -> null
        item.status == TodoStatus.OVERDUE ->
            stringResource(R.string.todo_overdue_since, formatDue(due, item.todo.deadlineTime, today)) to DeadlineTone.Overdue
        due == today -> formatDue(due, item.todo.dueTime, today, item.todo.endTime) to DeadlineTone.Today
        else -> formatDue(due, item.todo.dueTime, today, item.todo.endTime) to DeadlineTone.Later
    }
}

/**
 * "Overdue", "Today · Thu 17 Dec", "Tomorrow · Fri 18 Dec", "Sat 19 Dec", "Later in December",
 * "January 2027" or "No deadline"; on Done, "Yesterday · Wed 16 Dec", "Done on Sun 29 Nov".
 */
@Composable
fun sectionTitle(key: TodoSectionKey, today: LocalDate): String = when (key) {
    TodoSectionKey.Overdue -> stringResource(R.string.todo_section_overdue)
    TodoSectionKey.NoDeadline -> stringResource(R.string.todo_section_no_deadline)
    is TodoSectionKey.Day -> dayTitle(key.date, today, yesterday = false)
    is TodoSectionKey.DoneOn -> dayTitle(key.date, today, yesterday = true)
    is TodoSectionKey.Month ->
        if (key.month == YearMonth.from(today)) stringResource(R.string.todo_section_later_in, monthName(key.month, today, withYear = false))
        else monthName(key.month, today, withYear = key.month.year != today.year)
    is TodoSectionKey.Priority -> stringResource(
        when (key.priority) {
            TodoPriority.HIGH -> R.string.todo_section_priority_high
            TodoPriority.MEDIUM -> R.string.todo_section_priority_medium
            TodoPriority.LOW -> R.string.todo_section_priority_low
        },
    )
    TodoSectionKey.Done -> stringResource(R.string.todo_filter_done)
    is TodoSectionKey.JumpDone -> stringResource(R.string.todo_section_done_on, formatDueDate(key.date, today))
    is TodoSectionKey.JumpDue -> stringResource(R.string.todo_section_due_on, formatDueDate(key.date, today))
}

@Composable
private fun dayTitle(date: LocalDate, today: LocalDate, yesterday: Boolean): String = when {
    date == today -> stringResource(R.string.todo_section_today, formatDueDate(date, today))
    date == today.plusDays(1) && !yesterday -> stringResource(R.string.todo_section_tomorrow, formatDueDate(date, today))
    date == today.minusDays(1) && yesterday -> stringResource(R.string.todo_section_yesterday, formatDueDate(date, today))
    else -> formatDueDate(date, today)
}

/** "December", or "January 2027" in another year; standalone month names, as Vietnamese needs. */
@Composable
fun monthName(month: YearMonth, today: LocalDate, withYear: Boolean = month.year != today.year): String {
    val locale = currentLocale()
    val pattern = if (withYear) "LLLL yyyy" else "LLLL"
    return month.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
}

/**
 * The header's number: "3 left" for today, what is left for other dates, how many were done on
 * Done's days, nothing at 0.
 */
@Composable
fun sectionTrailing(section: TodoSection, today: LocalDate): String? {
    val count = when (section.key) {
        TodoSectionKey.Done, is TodoSectionKey.DoneOn, is TodoSectionKey.JumpDone, is TodoSectionKey.JumpDue -> section.items.size
        else -> section.openCount
    }
    if (count == 0) return null
    val isToday = (section.key as? TodoSectionKey.Day)?.date == today
    return if (isToday) pluralStringResource(R.plurals.today_left, count, count) else count.toString()
}
