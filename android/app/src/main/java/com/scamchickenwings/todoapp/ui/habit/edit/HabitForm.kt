package com.scamchickenwings.todoapp.ui.habit.edit

import com.scamchickenwings.todoapp.core.time.TimeSpan
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * What the S08 form holds. [chosenDays] is kept while "Every day" is selected, so switching back to
 * "Chosen days" shows the days picked before.
 */
data class HabitForm(
    val name: String = "",
    val description: String = "",
    val icon: HabitIcon = HabitIcon.Default,
    val color: StickerColor = StickerColor.Pink,
    val everyDay: Boolean = true,
    val chosenDays: Int = 0,
    val startDate: LocalDate,
    /** A16: check-ins a day needs. */
    val targetCount: Int = 1,
    /** D01: null when the habit has none; one that is off keeps its time. */
    val reminder: HabitReminder? = null,
    /** G08: null for any time. */
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
) : Serializable {
    val daysMask: Int get() = if (everyDay) DaysMask.EVERY_DAY else chosenDays

    fun toggleDay(day: DayOfWeek): HabitForm = copy(chosenDays = chosenDays xor DaysMask.bitOf(day))

    /**
     * D05. [saved] is the reminder the form opened with: without one, turning the switch off again
     * leaves nothing to save.
     */
    fun withReminderOn(on: Boolean, defaultTime: LocalTime, saved: HabitReminder?): HabitForm = copy(
        reminder = when {
            on -> (reminder ?: HabitReminder(defaultTime)).copy(enabled = true)
            saved == null -> null
            else -> reminder?.copy(enabled = false)
        },
    )

    fun withReminderTime(time: LocalTime): HabitForm = copy(reminder = reminder?.copy(time = time))

    fun withStartTime(time: LocalTime?): HabitForm =
        copy(startTime = time, endTime = TimeSpan.endAfterMove(startTime, endTime, time))

    fun suggestedEnd(): LocalTime = TimeSpan.suggestedEnd(startTime, endTime)

    fun toDraft() = HabitDraft(
        name = name,
        description = description,
        icon = icon.key,
        color = color.hex,
        daysMask = daysMask,
        startDate = startDate,
        targetCount = targetCount,
        reminder = reminder,
        startTime = startTime,
        endTime = endTime,
    )

    companion object {
        fun from(habit: Habit, reminder: HabitReminder? = null) = HabitForm(
            name = habit.name,
            description = habit.description.orEmpty(),
            icon = HabitIcon.fromKey(habit.icon),
            color = StickerColor.fromHex(habit.color),
            everyDay = habit.daysMask == DaysMask.EVERY_DAY,
            chosenDays = if (habit.daysMask == DaysMask.EVERY_DAY) 0 else habit.daysMask,
            startDate = habit.startDate,
            targetCount = habit.targetCount,
            reminder = reminder,
            startTime = habit.startTime,
            endTime = habit.endTime,
        )
    }
}

/** Which field shows each error. The banner counts fields, not rules. */
enum class FormField { Name, Description, Days, StartDate, EndTime }

val HabitError.field: FormField?
    get() = when (this) {
        HabitError.NAME_EMPTY, HabitError.NAME_TOO_LONG -> FormField.Name
        HabitError.DESCRIPTION_TOO_LONG -> FormField.Description
        HabitError.NO_DAYS_SELECTED -> FormField.Days
        HabitError.START_DATE_IN_PAST, HabitError.START_DATE_AFTER_CHECK_IN -> FormField.StartDate
        HabitError.END_WITHOUT_TIME, HabitError.END_NOT_AFTER_START -> FormField.EndTime
        else -> null
    }

/** The one error to show at each field (the first rule broken). */
fun Set<HabitError>.byField(): Map<FormField, HabitError> =
    mapNotNull { error -> error.field?.let { it to error } }.distinctBy { it.first }.toMap()
