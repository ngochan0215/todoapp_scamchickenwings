package com.scamchickenwings.todoapp.ui.todo

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.DeadlineTone
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoSection
import com.scamchickenwings.todoapp.ui.todo.list.TodoSectionKey
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** A deadline as the design writes it, "Thu 17 Dec", in the phone's language; with the year when it is not this year. */
@Composable
fun formatDueDate(date: LocalDate, today: LocalDate): String {
    val locale = currentLocale()
    val skeleton = if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

/** "Today, 14:00", "Today", "Fri 18 Dec, 09:00" or "Fri 18 Dec". */
@Composable
fun formatDue(date: LocalDate, time: LocalTime?, today: LocalDate): String = when {
    date == today && time != null -> stringResource(R.string.todo_due_today_at, formatTime(time))
    date == today -> stringResource(R.string.todo_due_today)
    time != null -> stringResource(R.string.todo_due_on_at, formatDueDate(date, today), formatTime(time))
    else -> formatDueDate(date, today)
}

/** A deadline written out in full, as on S10: "Wed 16 Dec, 23:59" or "Thu 17 Dec", without "Today". */
@Composable
fun formatDeadline(date: LocalDate, time: LocalTime?, today: LocalDate): String =
    if (time == null) formatDueDate(date, today)
    else stringResource(R.string.todo_due_on_at, formatDueDate(date, today), formatTime(time))

/** The row's deadline tag (Figma "Deadline tag"), or null for an open todo with no deadline. */
@Composable
fun deadlineTag(item: TodoListItem, today: LocalDate): Pair<String, DeadlineTone>? {
    val due = item.todo.dueDate
    return when {
        item.status == TodoStatus.DONE && item.doneTime != null ->
            stringResource(R.string.todo_done_at, formatTime(item.doneTime)) to DeadlineTone.Done
        due == null -> null
        item.status == TodoStatus.OVERDUE ->
            stringResource(R.string.todo_overdue_since, formatDue(due, item.todo.dueTime, today)) to DeadlineTone.Overdue
        due == today -> formatDue(due, item.todo.dueTime, today) to DeadlineTone.Today
        else -> formatDue(due, item.todo.dueTime, today) to DeadlineTone.Later
    }
}

/** "Overdue", "Today · Thu 17 Dec", "Fri 18 Dec" or "No deadline". */
@Composable
fun sectionTitle(key: TodoSectionKey, today: LocalDate): String = when (key) {
    TodoSectionKey.Overdue -> stringResource(R.string.todo_section_overdue)
    TodoSectionKey.NoDeadline -> stringResource(R.string.todo_section_no_deadline)
    is TodoSectionKey.Day ->
        if (key.date == today) stringResource(R.string.todo_section_today, formatDueDate(today, today))
        else formatDueDate(key.date, today)
}

/** What is left in the group: "3 left" for today, a plain count for the others, nothing at 0. */
@Composable
fun sectionTrailing(section: TodoSection, today: LocalDate): String? {
    val left = section.openCount
    if (left == 0) return null
    val isToday = (section.key as? TodoSectionKey.Day)?.date == today
    return if (isToday) pluralStringResource(R.plurals.today_left, left, left) else left.toString()
}
