package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertFalse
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
}
