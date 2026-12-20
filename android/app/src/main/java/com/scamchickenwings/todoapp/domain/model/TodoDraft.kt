package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime

/** What the user enters on the add/edit todo form (S11). */
data class TodoDraft(
    val title: String,
    val description: String? = null,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
) {
    /** All broken rules at once, so the form can show an error at each field (F06). */
    fun validate(): Set<TodoError> = buildSet {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) add(TodoError.TITLE_EMPTY)
        if (trimmedTitle.length > MAX_TITLE_LENGTH) add(TodoError.TITLE_TOO_LONG)
        if (dueTime != null && dueDate == null) add(TodoError.TIME_WITHOUT_DATE)
    }

    companion object {
        const val MAX_TITLE_LENGTH = 100
    }
}
