package com.scamchickenwings.todoapp.ui.todo.edit

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoFormTest {
    private val day = LocalDate.of(2026, 12, 17)
    private val five = LocalTime.of(17, 0)

    @Test fun `removing the date removes the time`() {
        val form = TodoForm(title = "Report", dueDate = day, dueTime = five)
        assertNull(form.withDate(null).dueTime)
        assertEquals(five, form.withDate(day.plusDays(1)).dueTime)
    }

    @Test fun `an edit keeps what the form has no field for`() {
        val todo = Todo(
            id = 7, title = "Report", description = null, priority = TodoPriority.HIGH,
            dueDate = day, dueTime = five, repeatDaysMask = null, isDone = false, doneAt = null,
        )
        val draft = TodoForm.from(todo).toDraft()
        assertEquals(TodoPriority.HIGH, draft.priority)
        assertEquals("", draft.description)
        assertEquals(day, draft.dueDate)
        assertEquals(five, draft.dueTime)
    }

    @Test fun `each error goes to its field`() {
        val errors = setOf(TodoError.TITLE_EMPTY, TodoError.TIME_WITHOUT_DATE, TodoError.NOT_FOUND).byField()
        assertEquals(mapOf(TodoFormField.Title to TodoError.TITLE_EMPTY, TodoFormField.Time to TodoError.TIME_WITHOUT_DATE), errors)
    }

    @Test fun `a blank title is the only error of an empty form`() {
        assertEquals(setOf(TodoError.TITLE_EMPTY), TodoForm().toDraft().validate(day.atTime(9, 0)))
    }

    @Test fun `a past deadline is refused unless it is the saved one`() {
        val now = day.atTime(9, 0)
        val yesterday = day.minusDays(1)
        val draft = TodoForm(title = "Report", dueDate = yesterday).toDraft()
        assertEquals(setOf(TodoError.DATE_IN_PAST), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.validate(now, savedDate = yesterday))
        assertEquals(setOf(TodoError.DATE_IN_PAST), draft.validate(now, savedDate = yesterday.minusDays(1)))
        assertEquals(emptySet<TodoError>(), draft.copy(dueDate = day).validate(now))
    }

    @Test fun `an earlier time today is refused unless it is the saved one`() {
        val now = day.atTime(9, 0, 40)
        val draft = TodoForm(title = "Report", dueDate = day, dueTime = LocalTime.of(8, 59)).toDraft()
        assertEquals(setOf(TodoError.TIME_IN_PAST), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.validate(now, savedDate = day, savedTime = LocalTime.of(8, 59)))
        // This minute still counts, and so does an earlier time on a later day.
        assertEquals(emptySet<TodoError>(), draft.copy(dueTime = LocalTime.of(9, 0)).validate(now))
        assertEquals(emptySet<TodoError>(), draft.copy(dueDate = day.plusDays(1)).validate(now))
    }

    @Test fun `removing the date or the time removes the end`() {
        val form = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = five.plusHours(1))
        assertNull(form.withDate(null).endTime)
        assertNull(form.withTime(null).endTime)
        assertEquals(five.plusHours(1), form.withDate(day.plusDays(1)).endTime)
    }

    @Test fun `moving the start keeps the length, unless it would pass midnight`() {
        val form = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = LocalTime.of(18, 30))
        assertEquals(LocalTime.of(10, 30), form.withTime(LocalTime.of(9, 0)).endTime)
        assertEquals(LocalTime.of(18, 30), form.withTime(LocalTime.of(23, 0)).endTime)
        assertNull(form.copy(endTime = null).withTime(LocalTime.of(9, 0)).endTime)
    }

    @Test fun `the end picker opens an hour after the start, on the same day`() {
        val form = TodoForm(dueDate = day, dueTime = five)
        assertEquals(LocalTime.of(18, 0), form.suggestedEnd())
        assertEquals(LocalTime.of(23, 59), form.copy(dueTime = LocalTime.of(23, 0)).suggestedEnd())
        assertEquals(LocalTime.of(17, 20), form.copy(endTime = LocalTime.of(17, 20)).suggestedEnd())
    }

    @Test fun `the end must come after the start`() {
        val now = day.atTime(9, 0)
        val draft = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = five).toDraft()
        assertEquals(setOf(TodoError.END_NOT_AFTER_START), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.copy(endTime = five.plusMinutes(1)).validate(now))
        assertEquals(setOf(TodoError.END_WITHOUT_TIME), draft.copy(dueTime = null).validate(now))
        assertEquals(mapOf(TodoFormField.EndTime to TodoError.END_NOT_AFTER_START), draft.validate(now).byField())
    }

    @Test fun `something under way can be added, something that ended cannot`() {
        val draft = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = LocalTime.of(18, 0)).toDraft()
        assertEquals(emptySet<TodoError>(), draft.validate(day.atTime(17, 30)))
        val evening = day.atTime(18, 1)
        assertEquals(setOf(TodoError.TIME_IN_PAST), draft.validate(evening))
        assertEquals(emptySet<TodoError>(), draft.validate(evening, savedDate = day, savedTime = five, savedEnd = LocalTime.of(18, 0)))
    }
}
