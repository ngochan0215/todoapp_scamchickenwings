package com.scamchickenwings.todoapp.ui.todo.edit

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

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
    /** D02: null when the todo has none; one that is off keeps its time. */
    val reminder: TodoReminder? = null,
) {
    fun withDate(date: LocalDate?): TodoForm = copy(dueDate = date, dueTime = if (date == null) null else dueTime)

    /**
     * D05. Turning it on keeps the time it had if that can still ring, otherwise suggests one.
     * [saved] is the reminder the form opened with: without one, turning the switch off again leaves
     * nothing to save.
     */
    fun withReminderOn(on: Boolean, now: LocalDateTime, defaultTime: LocalTime, saved: TodoReminder?): TodoForm = copy(
        reminder = when {
            on -> TodoReminder(
                reminder?.at?.takeIf { it > now && it <= endOfDeadline() } ?: suggestReminder(now, defaultTime),
            )
            saved == null -> null
            else -> reminder?.copy(enabled = false)
        },
    )

    fun withReminderAt(at: LocalDateTime): TodoForm = copy(reminder = reminder?.copy(at = at))

    /**
     * An hour before the deadline, or [defaultTime] on its day when it has no time, as long as that
     * is still ahead; then the latest time that is. Without a deadline, tomorrow.
     */
    private fun suggestReminder(now: LocalDateTime, defaultTime: LocalTime): LocalDateTime {
        val tomorrow = now.toLocalDate().plusDays(1).atTime(defaultTime)
        val due = dueDate ?: return tomorrow
        val soon = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
        val candidates = if (dueTime != null) {
            listOf(due.atTime(dueTime).minusHours(1), due.atTime(dueTime))
        } else {
            listOf(due.atTime(defaultTime), soon, due.atTime(LAST_MINUTE))
        }
        // Nothing fits an overdue todo; the form then asks for a time before the deadline.
        return candidates.firstOrNull { it > now && it <= endOfDeadline() } ?: tomorrow
    }

    private fun endOfDeadline(): LocalDateTime = dueDate?.atTime(dueTime ?: LocalTime.MAX) ?: LocalDateTime.MAX

    fun toDraft() = TodoDraft(
        title = title,
        description = description,
        priority = priority,
        dueDate = dueDate,
        dueTime = dueTime,
        reminder = reminder,
    )

    companion object {
        private val LAST_MINUTE: LocalTime = LocalTime.of(23, 59)

        fun from(todo: Todo, reminder: TodoReminder? = null) = TodoForm(
            title = todo.title,
            description = todo.description.orEmpty(),
            dueDate = todo.dueDate,
            dueTime = todo.dueTime,
            priority = todo.priority,
            reminder = reminder,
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
