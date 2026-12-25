package com.scamchickenwings.todoapp.ui.todo.edit

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.LocalDate
import java.time.LocalTime

/**
 * What the S11 form holds. [priority] has no field yet (B08), so an edit keeps the saved one. A time
 * only exists with a date: removing the date removes the time too.
 */
data class TodoForm(
    val title: String = "",
    val description: String = "",
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val priority: TodoPriority = TodoPriority.MEDIUM,
) {
    fun withDate(date: LocalDate?): TodoForm = copy(dueDate = date, dueTime = if (date == null) null else dueTime)

    fun toDraft() = TodoDraft(
        title = title,
        description = description,
        priority = priority,
        dueDate = dueDate,
        dueTime = dueTime,
    )

    companion object {
        fun from(todo: Todo) = TodoForm(
            title = todo.title,
            description = todo.description.orEmpty(),
            dueDate = todo.dueDate,
            dueTime = todo.dueTime,
            priority = todo.priority,
        )
    }
}

/** Which field shows each error. */
enum class TodoFormField { Title, Date, Time, Reminder }

val TodoError.field: TodoFormField?
    get() = when (this) {
        TodoError.TITLE_EMPTY, TodoError.TITLE_TOO_LONG -> TodoFormField.Title
        TodoError.DATE_IN_PAST -> TodoFormField.Date
        TodoError.TIME_IN_PAST, TodoError.TIME_WITHOUT_DATE -> TodoFormField.Time
        TodoError.REMINDER_IN_PAST, TodoError.REMINDER_AFTER_DEADLINE -> TodoFormField.Reminder
        TodoError.NOT_FOUND -> null
    }

/** The one error to show at each field (the first rule broken). */
fun Set<TodoError>.byField(): Map<TodoFormField, TodoError> =
    mapNotNull { error -> error.field?.let { it to error } }.distinctBy { it.first }.toMap()
