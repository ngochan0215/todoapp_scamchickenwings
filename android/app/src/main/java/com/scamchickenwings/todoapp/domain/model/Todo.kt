package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime

enum class TodoPriority { LOW, MEDIUM, HIGH }

/**
 * [dueTime] is only set together with [dueDate]. With an [endTime] the todo runs from [dueTime] to
 * [endTime] on that day; without one it has no length. [doneAt] is set exactly when [isDone] is true.
 */
data class Todo(
    val id: Long,
    val title: String,
    val description: String?,
    val priority: TodoPriority,
    val dueDate: LocalDate?,
    val dueTime: LocalTime?,
    val endTime: LocalTime? = null,
    val repeatDaysMask: Int?,
    val isDone: Boolean,
    val doneAt: Long?,
) {
    /** The moment the todo has to be done by: its end, or its only time. */
    val deadlineTime: LocalTime? get() = endTime ?: dueTime

    /**
     * B12: not done and past the deadline. Without a due time the todo is only overdue once its day
     * has ended; without a due date it is never overdue. Same rule as TodoDao.observeOverdue.
     */
    fun isOverdue(today: LocalDate, now: LocalTime): Boolean {
        if (isDone || dueDate == null) return false
        return dueDate < today || (dueDate == today && deadlineTime?.let { it < now } == true)
    }
}
