package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.LocalDate
import java.time.LocalDateTime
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
    /** B13: the weekdays it comes back on ([DaysMask]), or null. Only set together with [dueDate]. */
    val repeatDaysMask: Int?,
    val isDone: Boolean,
    val doneAt: Long?,
    /** B15: the category it is in, or null. */
    val categoryId: Long? = null,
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

    /**
     * B13: when the todo after this one is due: the first of its repeat days after [dueDate] that is
     * still ahead at [now], so finishing one late does not add another that is already overdue. Null
     * when it does not repeat.
     */
    fun nextRepeatDate(now: LocalDateTime): LocalDate? {
        val mask = repeatDaysMask ?: return null
        val due = dueDate ?: return null
        val today = now.toLocalDate()
        val first = maxOf(due.plusDays(1), today)
        // Eight days: today's time may have passed on a todo that repeats once a week.
        return (0L..7L).asSequence()
            .map { first.plusDays(it) }
            .filter { DaysMask.contains(mask, it.dayOfWeek) }
            .firstOrNull { !copy(dueDate = it, isDone = false).isOverdue(today, now.toLocalTime()) }
    }
}
