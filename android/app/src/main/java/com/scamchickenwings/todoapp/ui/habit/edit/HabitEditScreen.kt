package com.scamchickenwings.todoapp.ui.habit.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.CloseTopBar
import com.scamchickenwings.todoapp.ui.components.CountStepper
import com.scamchickenwings.todoapp.ui.components.DiscardDialog
import com.scamchickenwings.todoapp.ui.components.FieldError
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.RepeatOnField
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.TodoDatePickerDialog
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.components.TodoTimePickerDialog
import com.scamchickenwings.todoapp.ui.components.label
import com.scamchickenwings.todoapp.ui.habit.formatDate
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.reminder.ReminderFields
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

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
            targetCount = viewModel::setTargetCount,
            startDate = viewModel::setStartDate,
            startTime = viewModel::setStartTime,
            endTime = viewModel::setEndTime,
            reminderOn = viewModel::setReminderOn,
            reminderTime = viewModel::setReminderTime,
            save = viewModel::save,
            retry = viewModel::retry,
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
    val targetCount: (Int) -> Unit,
    val startDate: (LocalDate) -> Unit,
    val startTime: (LocalTime?) -> Unit,
    val endTime: (LocalTime?) -> Unit,
    val reminderOn: (Boolean) -> Unit,
    val reminderTime: (LocalTime) -> Unit,
    val save: () -> Unit,
    val retry: () -> Unit,
)

@Composable
fun HabitEditScreen(state: HabitEditState, onClose: () -> Unit, actions: HabitEditActions) {
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showStartPicker by rememberSaveable { mutableStateOf(false) }
    var showEndPicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    var saveTaps by remember { mutableIntStateOf(0) }
    // Save sits below the form, so the banner that says what is wrong may be scrolled out of view.
    LaunchedEffect(saveTaps) {
        if (saveTaps > 0 && state.fieldErrors.isNotEmpty()) scroll.animateScrollTo(0)
    }
    val close = { if (state.dirty) askDiscard = true else onClose() }
    BackHandler(enabled = state.dirty) { askDiscard = true }

    Scaffold(
        // Around all of it, so Save stays above the keyboard as well.
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars.
        contentWindowInsets = WindowInsets(0),
        topBar = {
            CloseTopBar(
                title = stringResource(if (state.isNew) R.string.habit_new else R.string.habit_edit),
                onClose = close,
            )
        },
        bottomBar = { SaveBar(enabled = !state.loading && !state.saving, failed = state.saveFailed, onSave = { saveTaps++; actions.save() }) },
    ) { padding ->
        if (state.loadFailed) {
            LoadFailedBanner(actions.retry, Modifier.padding(padding).padding(horizontal = Spacing.screenMargin))
        } else if (!state.loading) {
            FormBody(
                state = state,
                scroll = scroll,
                actions = actions,
                onOpenSheet = { showSheet = true },
                onOpenDatePicker = { showDatePicker = true },
                onOpenStartPicker = { showStartPicker = true },
                onOpenEndPicker = { showEndPicker = true },
                onOpenTimePicker = { showTimePicker = true },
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
        TodoDatePickerDialog(
            selected = state.form.startDate,
            earliest = state.earliestStart,
            onPick = { actions.startDate(it); showDatePicker = false },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showStartPicker) {
        TodoTimePickerDialog(
            selected = state.form.startTime ?: state.form.reminder?.time ?: state.defaultRemindTime,
            onPick = { actions.startTime(it); showStartPicker = false },
            onDismiss = { showStartPicker = false },
            clearLabel = stringResource(R.string.todo_remove_time),
            onClear = state.form.startTime?.let { { actions.startTime(null); showStartPicker = false } },
        )
    }
    if (showEndPicker) {
        TodoTimePickerDialog(
            selected = state.form.suggestedEnd(),
            onPick = { actions.endTime(it); showEndPicker = false },
            onDismiss = { showEndPicker = false },
            clearLabel = stringResource(R.string.todo_remove_end_time),
            onClear = state.form.endTime?.let { { actions.endTime(null); showEndPicker = false } },
        )
    }
    if (showTimePicker) {
        TodoTimePickerDialog(
            selected = state.form.reminder?.time ?: state.defaultRemindTime,
            onPick = { actions.reminderTime(it); showTimePicker = false },
            onDismiss = { showTimePicker = false },
        )
    }
    if (askDiscard) {
        DiscardDialog(onDiscard = { askDiscard = false; onClose() }, onKeep = { askDiscard = false })
    }
}

@Composable
private fun FormBody(
    state: HabitEditState,
    scroll: ScrollState,
    actions: HabitEditActions,
    onOpenSheet: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenStartPicker: () -> Unit,
    onOpenEndPicker: () -> Unit,
    onOpenTimePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val errors = state.fieldErrors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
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
            RepeatOnField(
                mask = form.chosenDays,
                weekStart = state.weekStart,
                onToggle = actions.toggleDay,
                error = errors[FormField.Days]?.let { stringResource(it.message) },
            )
        }
        CountStepper(
            label = stringResource(R.string.habit_times_a_day),
            hint = stringResource(R.string.habit_times_a_day_hint),
            value = form.targetCount,
            onValueChange = actions.targetCount,
            range = 1..HabitDraft.MAX_TARGET_COUNT,
        )
        PickerField(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.habit_start_date),
            value = formatDate(form.startDate),
            onClick = onOpenDatePicker,
            error = errors[FormField.StartDate]?.let { stringResource(it.message) },
        )
        // G08: not in the design; as the Time and End time fields of S11.
        Column {
            PickerField(
                icon = R.drawable.ic_clock,
                label = stringResource(R.string.todo_time),
                value = form.startTime?.let { formatTime(it) } ?: stringResource(R.string.todo_any_time),
                onClick = onOpenStartPicker,
            )
            PickerField(
                icon = R.drawable.ic_clock,
                label = stringResource(R.string.todo_end_time),
                value = form.endTime?.let { formatTime(it) } ?: stringResource(R.string.todo_no_end_time),
                onClick = onOpenEndPicker,
                enabled = form.startTime != null,
                error = errors[FormField.EndTime]?.let { stringResource(it.message) },
            )
            Text(
                stringResource(R.string.habit_time_hint),
                modifier = Modifier.padding(horizontal = Spacing.x4, vertical = Spacing.x8),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ReminderFields(on = form.reminder?.enabled == true, onChange = actions.reminderOn) {
            PickerField(
                icon = R.drawable.ic_clock,
                label = stringResource(R.string.reminder_time),
                value = form.reminder?.let { formatTime(it.time) }.orEmpty(),
                onClick = onOpenTimePicker,
            )
        }
        Spacer(Modifier.height(Spacing.x8))
    }
}

@Composable
private fun SaveBar(enabled: Boolean, failed: Boolean, onSave: () -> Unit) {
    ActionBar {
        if (failed) FieldError(stringResource(R.string.error_not_saved), Modifier.padding(bottom = Spacing.x8))
        PrimaryButton(text = stringResource(R.string.habit_save), onClick = onSave, enabled = enabled)
    }
}

internal val HabitError.message: Int
    get() = when (this) {
        HabitError.NAME_EMPTY -> R.string.habit_error_name_empty
        HabitError.NAME_TOO_LONG -> R.string.habit_error_name_too_long
        HabitError.DESCRIPTION_TOO_LONG -> R.string.habit_error_description_too_long
        HabitError.NO_DAYS_SELECTED -> R.string.habit_error_no_days
        HabitError.START_DATE_IN_PAST -> R.string.habit_error_start_in_past
        HabitError.START_DATE_AFTER_CHECK_IN -> R.string.habit_error_start_after_check_in
        HabitError.END_WITHOUT_TIME -> R.string.todo_error_end_without_time
        HabitError.END_NOT_AFTER_START -> R.string.todo_error_end_not_after_start
        else -> R.string.error_generic
    }
