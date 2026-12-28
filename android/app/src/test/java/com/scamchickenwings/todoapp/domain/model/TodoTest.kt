package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoTest {
    private val today = LocalDate.of(2026, 12, 19)
    private val noon = LocalTime.of(12, 0)

    private fun todo(dueDate: LocalDate?, dueTime: LocalTime? = null, isDone: Boolean = false) = Todo(
        id = 1, title = "Pay rent", description = null, priority = TodoPriority.MEDIUM,
        dueDate = dueDate, dueTime = dueTime, repeatDaysMask = null,
        isDone = isDone, doneAt = if (isDone) 1L else null,
    )

    @Test fun `a past due date is overdue`() =
        assertTrue(todo(today.minusDays(1)).isOverdue(today, noon))

    @Test fun `due today without a time is not overdue until the day ends`() =
        assertFalse(todo(today).isOverdue(today, LocalTime.of(23, 59)))

    @Test fun `due today at a passed time is overdue`() {
        assertTrue(todo(today, LocalTime.of(11, 59)).isOverdue(today, noon))
        assertFalse(todo(today, noon).isOverdue(today, noon))
    }

    @Test fun `with an end time it is overdue after the end, not the start`() {
        val lesson = todo(today, LocalTime.of(11, 0)).copy(endTime = LocalTime.of(12, 30))
        assertFalse(lesson.isOverdue(today, noon))
        assertTrue(lesson.isOverdue(today, LocalTime.of(12, 31)))
    }

    @Test fun `done or without a deadline is never overdue`() {
        assertFalse(todo(today.minusDays(3), isDone = true).isOverdue(today, noon))
        assertFalse(todo(null).isOverdue(today, noon))
    }

    // B13

    // The 19th is a Saturday.
    private fun repeating(due: LocalDate, vararg days: DayOfWeek, time: LocalTime? = null) =
        todo(due, time).copy(repeatDaysMask = DaysMask.of(days.toSet()))

    @Test fun `the next repeat is the first chosen day after the deadline`() {
        val todo = repeating(today, DayOfWeek.MONDAY, DayOfWeek.SATURDAY)
        assertEquals(LocalDate.of(2026, 12, 21), todo.nextRepeatDate(today.atTime(noon)))
        // Finished early: still counted from its own deadline.
        assertEquals(LocalDate.of(2026, 12, 21), todo.nextRepeatDate(today.minusDays(4).atTime(noon)))
        assertEquals(today.plusWeeks(1), repeating(today, DayOfWeek.SATURDAY).nextRepeatDate(today.atTime(noon)))
    }

    @Test fun `a repeat finished late skips the days that have passed`() {
        val everyDay = repeating(today.minusDays(10), *DayOfWeek.entries.toTypedArray(), time = LocalTime.of(9, 0))
        assertEquals(today, everyDay.nextRepeatDate(today.atTime(8, 0)))
        assertEquals("today's 9:00 has passed", today.plusDays(1), everyDay.nextRepeatDate(today.atTime(noon)))
        val weekly = repeating(today.minusWeeks(2), DayOfWeek.SATURDAY, time = LocalTime.of(9, 0))
        assertEquals(today.plusWeeks(1), weekly.nextRepeatDate(today.atTime(noon)))
    }

    @Test fun `a todo that does not repeat has no next date`() =
        assertNull(todo(today).nextRepeatDate(today.atTime(noon)))
}
