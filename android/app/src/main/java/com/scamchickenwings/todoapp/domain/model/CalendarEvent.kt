package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * One event in Google Calendar. Without [time] it lasts all day; without [endTime] it ends the moment it
 * starts, because the app does not make up a length.
 */
data class CalendarEvent(val title: String, val date: LocalDate, val time: LocalTime?, val endTime: LocalTime? = null)

private const val DONE_MARK = "✓ "

/** G07: a todo's event, or null without a deadline. The description stays on the phone. */
fun Todo.toCalendarEvent(): CalendarEvent? {
    val date = dueDate ?: return null
    return CalendarEvent(title = if (isDone) DONE_MARK + title else title, date = date, time = dueTime, endTime = endTime)
}

/**
 * Whether a todo that has no event yet should get one. Todos done before [today] are left out, so
 * connecting does not fill the calendar with years of history.
 */
fun Todo.startsInCalendar(today: LocalDate): Boolean = dueDate != null && (!isDone || dueDate >= today)
