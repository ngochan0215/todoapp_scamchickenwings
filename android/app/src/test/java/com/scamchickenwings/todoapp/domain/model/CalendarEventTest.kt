package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarEventTest {
    private val today = LocalDate.of(2026, 12, 14)

    private fun todo(due: LocalDate?, time: LocalTime? = null, done: Boolean = false) = Todo(
        id = 1, title = "Buy milk", description = "secret", priority = TodoPriority.MEDIUM, dueDate = due,
        dueTime = time, repeatDaysMask = null, isDone = done, doneAt = if (done) 1L else null,
    )

    @Test fun `the event has the todo's title, date and time`() {
        assertEquals(CalendarEvent("Buy milk", today, null), todo(today).toCalendarEvent())
        assertEquals(CalendarEvent("Buy milk", today, LocalTime.NOON), todo(today, LocalTime.NOON).toCalendarEvent())
    }

    @Test fun `an end time goes into the event`() {
        val lesson = todo(today, LocalTime.NOON).copy(endTime = LocalTime.of(13, 30))
        assertEquals(CalendarEvent("Buy milk", today, LocalTime.NOON, LocalTime.of(13, 30)), lesson.toCalendarEvent())
    }

    @Test fun `no deadline gives no event`() = assertNull(todo(due = null).toCalendarEvent())

    @Test fun `done puts a tick before the title`() =
        assertEquals("✓ Buy milk", todo(today, done = true).toCalendarEvent()?.title)

    @Test fun `old done todos do not start in the calendar, overdue ones do`() {
        val yesterday = today.minusDays(1)
        assertFalse(todo(yesterday, done = true).startsInCalendar(today))
        assertTrue(todo(yesterday).startsInCalendar(today))
        assertTrue(todo(today, done = true).startsInCalendar(today))
        assertFalse(todo(due = null).startsInCalendar(today))
    }
}
