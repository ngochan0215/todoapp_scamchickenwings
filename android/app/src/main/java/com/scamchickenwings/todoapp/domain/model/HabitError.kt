package com.scamchickenwings.todoapp.domain.model

enum class HabitError {
    // Form
    NAME_EMPTY,
    NAME_TOO_LONG,
    DESCRIPTION_TOO_LONG,
    NO_DAYS_SELECTED,
    START_DATE_IN_PAST,
    START_DATE_AFTER_CHECK_IN,
    TARGET_OUT_OF_RANGE,
    END_WITHOUT_TIME,
    END_NOT_AFTER_START,

    // Check-in
    NOT_TODAY,
    NOT_STARTED,
    NOT_SCHEDULED,
    NOT_FOUND,
    NOTE_TOO_LONG,
}

/**
 * Thrown by HabitRepository when a rule is broken; nothing has been saved. ViewModels turn [errors]
 * into messages.
 */
class HabitRuleException(val errors: Set<HabitError>) : Exception("Habit rules broken: $errors") {
    constructor(error: HabitError) : this(setOf(error))
}
