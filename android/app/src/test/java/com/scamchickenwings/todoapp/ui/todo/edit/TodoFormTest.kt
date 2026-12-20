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
        assertEquals(setOf(TodoError.TITLE_EMPTY), TodoForm().toDraft().validate())
    }
}
