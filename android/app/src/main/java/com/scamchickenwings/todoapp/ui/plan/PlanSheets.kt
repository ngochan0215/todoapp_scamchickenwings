package com.scamchickenwings.todoapp.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.ui.components.CountStepper
import com.scamchickenwings.todoapp.ui.components.OptionSheet
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.RepeatOnField
import com.scamchickenwings.todoapp.ui.components.TodoDatePickerDialog
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.components.TodoTimePickerDialog
import com.scamchickenwings.todoapp.ui.habit.edit.message
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.todo.edit.PriorityChoice
import com.scamchickenwings.todoapp.ui.todo.edit.message
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** H03: change a suggested todo before it is added. The fields of S11 that the AI fills in. */
@Composable
fun PlannedTodoSheet(todo: PlannedTodo, now: LocalDateTime, onSave: (PlannedTodo) -> Unit, onDismiss: () -> Unit) {
    var form by rememberSaveable { mutableStateOf(todo) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val today = now.toLocalDate()
    val errors = form.toDraft().validate(now)

    @Composable
    fun error(vararg shown: TodoError): String? = shown.firstOrNull { it in errors }?.let { stringResource(it.message) }

    OptionSheet(title = stringResource(R.string.plan_edit_todo), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.x16)) {
            TodoTextField(
                value = form.title,
                onValueChange = { form = form.copy(title = it) },
                label = stringResource(R.string.todo_title),
                maxLength = TodoDraft.MAX_TITLE_LENGTH,
                error = error(TodoError.TITLE_EMPTY, TodoError.TITLE_TOO_LONG),
            )
            TodoTextField(
                value = form.description,
                onValueChange = { form = form.copy(description = it) },
                label = stringResource(R.string.todo_description),
                maxLength = null,
                singleLine = false,
            )
            PriorityChoice(form.priority) { form = form.copy(priority = it) }
            Column {
                PickerField(
                    icon = R.drawable.ic_calendar,
                    label = stringResource(R.string.todo_date),
                    value = form.dueDate?.let { formatDueDate(it, today) } ?: stringResource(R.string.todo_no_date),
                    onClick = { pickDate = true },
                    error = error(TodoError.DATE_IN_PAST),
                )
                PickerField(
                    icon = R.drawable.ic_clock,
                    label = stringResource(R.string.todo_time),
                    value = form.dueTime?.let { formatTime(it) } ?: stringResource(R.string.todo_any_time),
                    onClick = { pickTime = true },
                    enabled = form.dueDate != null,
                    error = error(TodoError.TIME_IN_PAST),
                )
            }
            PrimaryButton(stringResource(R.string.plan_edit_save), onClick = { onSave(form) }, enabled = errors.isEmpty())
        }
    }
    if (pickDate) {
        TodoDatePickerDialog(
            selected = form.dueDate?.takeIf { it >= today } ?: today,
            earliest = today,
            onPick = { form = form.copy(dueDate = it); pickDate = false },
            onDismiss = { pickDate = false },
            clearLabel = stringResource(R.string.todo_remove_date),
            onClear = form.dueDate?.let { { form = form.copy(dueDate = null, dueTime = null); pickDate = false } },
        )
    }
    if (pickTime) {
        TodoTimePickerDialog(
            selected = form.dueTime ?: DefaultTime,
            onPick = { form = form.copy(dueTime = it); pickTime = false },
            onDismiss = { pickTime = false },
            clearLabel = stringResource(R.string.todo_remove_time),
            onClear = form.dueTime?.let { { form = form.copy(dueTime = null); pickTime = false } },
        )
    }
}

/** H03: change a suggested habit before it is added. Icon and colour can be changed afterwards on S08. */
@Composable
fun PlannedHabitSheet(
    habit: PlannedHabit,
    today: LocalDate,
    weekStart: DayOfWeek,
    onSave: (PlannedHabit) -> Unit,
    onDismiss: () -> Unit,
) {
    var form by rememberSaveable { mutableStateOf(habit) }
    val errors = form.toDraft(today).validate(today)

    @Composable
    fun error(vararg shown: HabitError): String? = shown.firstOrNull { it in errors }?.let { stringResource(it.message) }

    OptionSheet(title = stringResource(R.string.plan_edit_habit), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.x16)) {
            TodoTextField(
                value = form.name,
                onValueChange = { form = form.copy(name = it) },
                label = stringResource(R.string.habit_name),
                maxLength = HabitDraft.MAX_NAME_LENGTH,
                error = error(HabitError.NAME_EMPTY, HabitError.NAME_TOO_LONG),
            )
            TodoTextField(
                value = form.description,
                onValueChange = { form = form.copy(description = it) },
                label = stringResource(R.string.habit_description),
                maxLength = HabitDraft.MAX_DESCRIPTION_LENGTH,
                error = error(HabitError.DESCRIPTION_TOO_LONG),
                singleLine = false,
            )
            RepeatOnField(
                mask = form.daysMask,
                weekStart = weekStart,
                onToggle = { form = form.copy(daysMask = form.daysMask xor DaysMask.bitOf(it)) },
                error = error(HabitError.NO_DAYS_SELECTED),
            )
            CountStepper(
                label = stringResource(R.string.habit_times_a_day),
                hint = stringResource(R.string.habit_times_a_day_hint),
                value = form.targetCount,
                onValueChange = { form = form.copy(targetCount = it) },
                range = 1..HabitDraft.MAX_TARGET_COUNT,
            )
            PrimaryButton(stringResource(R.string.plan_edit_save), onClick = { onSave(form) }, enabled = errors.isEmpty())
        }
    }
}

private val DefaultTime: LocalTime = LocalTime.of(9, 0)
