package com.scamchickenwings.todoapp.ui.habit.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.CloseTopBar
import com.scamchickenwings.todoapp.ui.components.FieldError
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.components.WeekdayToggle
import com.scamchickenwings.todoapp.ui.components.label
import com.scamchickenwings.todoapp.ui.habit.formatDate
import com.scamchickenwings.todoapp.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate

private const val DAY_MS = 86_400_000L

@Composable
fun HabitEditRoute(onClose: () -> Unit, viewModel: HabitEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Saved, or the habit was deleted elsewhere: nothing left to edit.
    LaunchedEffect(state.saved, state.notFound) {
        if (state.saved || state.notFound) onClose()
    }
    HabitEditScreen(
        state = state,
        onClose = onClose,
        actions = HabitEditActions(
            name = viewModel::setName,
            description = viewModel::setDescription,
            icon = viewModel::setIcon,
            color = viewModel::setColor,
            everyDay = viewModel::setEveryDay,
            toggleDay = viewModel::toggleDay,
            startDate = viewModel::setStartDate,
            save = viewModel::save,
        ),
    )
}

class HabitEditActions(
    val name: (String) -> Unit,
    val description: (String) -> Unit,
    val icon: (com.scamchickenwings.todoapp.ui.components.HabitIcon) -> Unit,
    val color: (com.scamchickenwings.todoapp.ui.theme.StickerColor) -> Unit,
    val everyDay: (Boolean) -> Unit,
    val toggleDay: (DayOfWeek) -> Unit,
    val startDate: (LocalDate) -> Unit,
    val save: () -> Unit,
)

@Composable
fun HabitEditScreen(state: HabitEditState, onClose: () -> Unit, actions: HabitEditActions) {
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val close = { if (state.dirty) askDiscard = true else onClose() }
    BackHandler(enabled = state.dirty) { askDiscard = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars.
        contentWindowInsets = WindowInsets(0),
        topBar = {
            CloseTopBar(
                title = stringResource(if (state.isNew) R.string.habit_new else R.string.habit_edit),
                onClose = close,
            )
        },
        bottomBar = { ActionBar(enabled = !state.loading && !state.saving, onSave = actions.save) },
    ) { padding ->
        if (!state.loading) {
            FormBody(
                state = state,
                actions = actions,
                onOpenSheet = { showSheet = true },
                onOpenDatePicker = { showDatePicker = true },
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (showSheet) {
        IconColourSheet(
            icon = state.form.icon,
            color = state.form.color,
            onIcon = actions.icon,
            onColor = actions.color,
            onDismiss = { showSheet = false },
        )
    }
    if (showDatePicker) {
        StartDatePicker(
            selected = state.form.startDate,
            earliest = state.earliestStart,
            onPick = { actions.startDate(it); showDatePicker = false },
            onDismiss = { showDatePicker = false },
        )
    }
    if (askDiscard) {
        DiscardDialog(onDiscard = { askDiscard = false; onClose() }, onKeep = { askDiscard = false })
    }
}

@Composable
private fun FormBody(
    state: HabitEditState,
    actions: HabitEditActions,
    onOpenSheet: () -> Unit,
    onOpenDatePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val errors = state.fieldErrors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Spacing.screenMargin, vertical = Spacing.x8),
        verticalArrangement = Arrangement.spacedBy(Spacing.x16),
    ) {
        if (errors.isNotEmpty()) {
            Banner(pluralStringResource(R.plurals.form_errors_banner, errors.size, errors.size), BannerTone.Overdue)
        }
        if (state.warnTodayUnscheduled) {
            Banner(stringResource(R.string.habit_today_unscheduled_warning), BannerTone.Warning)
        }
        TodoTextField(
            value = form.name,
            onValueChange = actions.name,
            label = stringResource(R.string.habit_name),
            maxLength = HabitDraft.MAX_NAME_LENGTH,
            error = errors[FormField.Name]?.let { stringResource(it.message) },
        )
        TodoTextField(
            value = form.description,
            onValueChange = actions.description,
            label = stringResource(R.string.habit_description),
            maxLength = HabitDraft.MAX_DESCRIPTION_LENGTH,
            placeholder = stringResource(R.string.habit_description_hint),
            error = errors[FormField.Description]?.let { stringResource(it.message) },
            singleLine = false,
        )
        PickerField(
            icon = form.icon.drawable,
            label = stringResource(R.string.habit_icon_colour),
            value = stringResource(R.string.habit_icon_colour_value, stringResource(form.icon.label), stringResource(form.color.label)),
            onClick = onOpenSheet,
            leading = { IconTile(form.icon, form.color, Modifier.size(32.dp)) },
        )
        SegmentedChoice(
            options = listOf(stringResource(R.string.habit_every_day), stringResource(R.string.habit_chosen_days)),
            selectedIndex = if (form.everyDay) 0 else 1,
            onSelect = { actions.everyDay(it == 0) },
        )
        if (!form.everyDay) {
            RepeatOn(form.chosenDays, errors[FormField.Days], actions.toggleDay)
        }
        PickerField(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.habit_start_date),
            value = formatDate(form.startDate),
            onClick = onOpenDatePicker,
            error = errors[FormField.StartDate]?.let { stringResource(it.message) },
        )
        Spacer(Modifier.height(Spacing.x8))
    }
}

@Composable
private fun RepeatOn(mask: Int, error: HabitError?, onToggle: (DayOfWeek) -> Unit) {
    val letters = stringArrayResource(R.array.weekday_letters)
    val names = stringArrayResource(R.array.weekday_names)
    Column {
        Text(stringResource(R.string.habit_repeat_on), style = com.scamchickenwings.todoapp.ui.theme.TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(Spacing.x8))
        // Monday first, like the stored mask; follows Settings.weekStartDay once F03 exposes it.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DayOfWeek.entries.forEach { day ->
                WeekdayToggle(
                    letter = letters[day.value - 1],
                    name = names[day.value - 1],
                    checked = DaysMask.contains(mask, day),
                    onCheckedChange = { onToggle(day) },
                    isError = error != null,
                )
            }
        }
        if (error != null) {
            Spacer(Modifier.height(Spacing.x8))
            FieldError(stringResource(error.message))
        }
    }
}

@Composable
private fun ActionBar(enabled: Boolean, onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PrimaryButton(
                text = stringResource(R.string.habit_save),
                onClick = onSave,
                enabled = enabled,
                modifier = Modifier.padding(horizontal = Spacing.screenMargin, vertical = Spacing.x12),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDatePicker(
    selected: LocalDate,
    earliest: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker works in UTC milliseconds at midnight.
    val earliestMs = earliest.toEpochDay() * DAY_MS
    val selectable = remember(earliestMs) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= earliestMs
            override fun isSelectableYear(year: Int) = year >= earliest.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = selected.toEpochDay() * DAY_MS,
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / DAY_MS)) } ?: onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}

/** Dialogs are only for what can't be undone: dropping what was typed is one of those. */
@Composable
private fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        text = { Text(stringResource(R.string.discard_body)) },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text(stringResource(R.string.discard_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.discard_keep)) } },
    )
}

private val HabitError.message: Int
    get() = when (this) {
        HabitError.NAME_EMPTY -> R.string.habit_error_name_empty
        HabitError.NAME_TOO_LONG -> R.string.habit_error_name_too_long
        HabitError.DESCRIPTION_TOO_LONG -> R.string.habit_error_description_too_long
        HabitError.NO_DAYS_SELECTED -> R.string.habit_error_no_days
        HabitError.START_DATE_IN_PAST -> R.string.habit_error_start_in_past
        HabitError.START_DATE_AFTER_CHECK_IN -> R.string.habit_error_start_after_check_in
        else -> R.string.error_generic
    }
