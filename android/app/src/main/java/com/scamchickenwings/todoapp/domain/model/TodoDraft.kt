package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What the user enters on the add/edit todo form (S11). */
data class TodoDraft(
    val title: String,
    val description: String? = null,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    /** B13: weekdays to repeat on ([DaysMask]), or null for once. */
    val repeatDaysMask: Int? = null,
    /** B15: null for no category. */
    val categoryId: Long? = null,
    /** D02: null for no reminder. */
    val reminder: TodoReminder? = null,
) {
    /**
     * All broken rules at once, so the form can show an error at each field (F06). A deadline before
     * [now] is refused (a day before today, or an earlier time today), except the saved one: an
     * overdue todo can still be edited without moving it. With an end time the end is what counts, so
     * something already under way can be added. A reminder that is on must be after [now], unless it
     * is the saved one, and not after the deadline, or the start when there is an end time (D02).
     */
    fun validate(
        now: LocalDateTime,
        savedDate: LocalDate? = null,
        savedTime: LocalTime? = null,
        savedEnd: LocalTime? = null,
        savedReminder: TodoReminder? = null,
    ): Set<TodoError> = buildSet {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) add(TodoError.TITLE_EMPTY)
        if (trimmedTitle.length > MAX_TITLE_LENGTH) add(TodoError.TITLE_TOO_LONG)
        val today = now.toLocalDate()
        if (dueDate != null && dueDate < today && dueDate != savedDate) add(TodoError.DATE_IN_PAST)
        // Minutes only: a time picked at 9:00 is still fine at 9:00:40.
        val thisMinute = now.toLocalTime().withSecond(0).withNano(0)
        val keepsSaved = dueDate == savedDate && dueTime == savedTime && endTime == savedEnd
        val endsAfterStart = endTime == null || dueTime == null || endTime > dueTime
        val deadlineTime = if (endsAfterStart) endTime ?: dueTime else dueTime
        if (dueDate == today && deadlineTime != null && deadlineTime < thisMinute && !keepsSaved) add(TodoError.TIME_IN_PAST)
        if (dueTime != null && dueDate == null) add(TodoError.TIME_WITHOUT_DATE)
        if (endTime != null && dueTime == null) add(TodoError.END_WITHOUT_TIME)
        if (!endsAfterStart) add(TodoError.END_NOT_AFTER_START)
        if (repeatDaysMask != null && dueDate == null) add(TodoError.REPEAT_WITHOUT_DATE)
        if (reminder != null && reminder.enabled) {
            if (reminder.at <= now && reminder != savedReminder) add(TodoError.REMINDER_IN_PAST)
            // Without a time the deadline is the end of its day. With an end time the start counts.
            val deadline = dueDate?.atTime(dueTime ?: LocalTime.MAX)
            if (deadline != null && reminder.at > deadline) add(TodoError.REMINDER_AFTER_DEADLINE)
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 100
    }
}
