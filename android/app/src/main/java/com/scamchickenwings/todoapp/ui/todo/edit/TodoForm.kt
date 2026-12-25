package com.scamchickenwings.todoapp.ui.todo.edit

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * What the S11 form holds. [priority] has no field yet (B08), so an edit keeps the saved one. A time
 * only exists with a date, and an end time only with a time: removing one removes what depends on it.
 */
data class TodoForm(
    val title: String = "",
    val description: String = "",
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val priority: TodoPriority = TodoPriority.MEDIUM,
) {
    fun withDate(date: LocalDate?): TodoForm =
        if (date == null) copy(dueDate = null, dueTime = null, endTime = null) else copy(dueDate = date)

    /** Moving the start moves the end with it, so the length stays, unless that would pass midnight. */
    fun withTime(time: LocalTime?): TodoForm {
        if (time == null) return copy(dueTime = null, endTime = null)
        if (dueTime == null || endTime == null) return copy(dueTime = time)
        val movedEnd = time.plus(Duration.between(dueTime, endTime))
        return copy(dueTime = time, endTime = if (movedEnd > time) movedEnd else endTime)
    }

    /** Where the end picker opens: the chosen end, or an hour after the start. Nothing is set until OK. */
    fun suggestedEnd(): LocalTime {
        val start = dueTime ?: return LocalTime.NOON
        return endTime ?: start.plusHours(1).takeIf { it > start } ?: LocalTime.of(23, 59)
    }

    fun toDraft() = TodoDraft(
        title = title,
        description = description,
        priority = priority,
        dueDate = dueDate,
        dueTime = dueTime,
        endTime = endTime,
    )

    companion object {
        fun from(todo: Todo) = TodoForm(
            title = todo.title,
            description = todo.description.orEmpty(),
            dueDate = todo.dueDate,
            dueTime = todo.dueTime,
            endTime = todo.endTime,
            priority = todo.priority,
        )
    }
}

/** Which field shows each error. */
enum class TodoFormField { Title, Date, Time, EndTime }

val TodoError.field: TodoFormField?
    get() = when (this) {
        TodoError.TITLE_EMPTY, TodoError.TITLE_TOO_LONG -> TodoFormField.Title
        TodoError.DATE_IN_PAST -> TodoFormField.Date
        TodoError.TIME_IN_PAST, TodoError.TIME_WITHOUT_DATE -> TodoFormField.Time
        TodoError.END_WITHOUT_TIME, TodoError.END_NOT_AFTER_START -> TodoFormField.EndTime
        TodoError.NOT_FOUND -> null
    }

/** The one error to show at each field (the first rule broken). */
fun Set<TodoError>.byField(): Map<TodoFormField, TodoError> =
    mapNotNull { error -> error.field?.let { it to error } }.distinctBy { it.first }.toMap()
