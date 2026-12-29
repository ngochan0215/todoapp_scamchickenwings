package com.scamchickenwings.todoapp.domain.model

enum class TodoError {
    // Form
    TITLE_EMPTY,
    TITLE_TOO_LONG,
    DATE_IN_PAST,
    TIME_IN_PAST,
    TIME_WITHOUT_DATE,
    END_WITHOUT_TIME,
    END_NOT_AFTER_START,
    REPEAT_WITHOUT_DATE,
    REMINDER_IN_PAST,
    REMINDER_AFTER_DEADLINE,

    NOT_FOUND,
}

/**
 * Thrown by TodoRepository when a rule is broken; nothing has been saved. ViewModels turn [errors]
 * into messages.
 */
class TodoRuleException(val errors: Set<TodoError>) : Exception("Todo rules broken: $errors") {
    constructor(error: TodoError) : this(setOf(error))
}
