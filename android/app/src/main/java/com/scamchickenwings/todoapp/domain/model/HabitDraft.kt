package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.LocalDate
import java.time.LocalTime

/** What the user enters on the add/edit habit form. */
data class HabitDraft(
        val name: String,
        val description: String? = null,
        val icon: String,
        val color: String,
        val daysMask: Int = DaysMask.EVERY_DAY,
        val startDate: LocalDate,
        /** A16: check-ins a day needs to count as done. */
        val targetCount: Int = 1,
        /** D01: null for no reminder. */
        val reminder: HabitReminder? = null,
        /** G08: null for any time. */
        val startTime: LocalTime? = null,
        val endTime: LocalTime? = null,
) {
    /**
     * All broken rules at once, so the form can show an error at each field. [currentStartDate] is
     * null for a new habit. Missed days cannot be checked in, so a start date may not add past
     * days: it must be today or later, or not earlier than the one already saved.
     */
    fun validate(today: LocalDate, currentStartDate: LocalDate? = null): Set<HabitError> =
            buildSet {
                val trimmedName = name.trim()
                if (trimmedName.isEmpty()) add(HabitError.NAME_EMPTY)
                if (trimmedName.length > MAX_NAME_LENGTH) add(HabitError.NAME_TOO_LONG)
                if ((description?.trim()?.length ?: 0) > MAX_DESCRIPTION_LENGTH)
                        add(HabitError.DESCRIPTION_TOO_LONG)
                if (!DaysMask.isValid(daysMask)) add(HabitError.NO_DAYS_SELECTED)
                val earliest =
                        if (currentStartDate != null) minOf(today, currentStartDate) else today
                if (startDate < earliest) add(HabitError.START_DATE_IN_PAST)
                if (targetCount !in 1..MAX_TARGET_COUNT) add(HabitError.TARGET_OUT_OF_RANGE)
                if (endTime != null && startTime == null) add(HabitError.END_WITHOUT_TIME)
                if (endTime != null && startTime != null && endTime <= startTime)
                        add(HabitError.END_NOT_AFTER_START)
            }

    companion object {
        const val MAX_NAME_LENGTH = 50
        const val MAX_DESCRIPTION_LENGTH = 200
        const val MAX_TARGET_COUNT = 99
        /** A14: the note on a check-in. */
        const val MAX_NOTE_LENGTH = 200
    }
}
