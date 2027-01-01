package com.scamchickenwings.todoapp.ui.todo.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.category.CategoryEditSheet
import com.scamchickenwings.todoapp.ui.category.CategoryPickerSheet
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.CloseTopBar
import com.scamchickenwings.todoapp.ui.components.DiscardDialog
import com.scamchickenwings.todoapp.ui.components.FieldError
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.RepeatOnField
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.TodoDatePickerDialog
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.components.TodoTimePickerDialog
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.reminder.ReminderFields
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.formatDue
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.label
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Where the time picker opens when the todo has a date but no time yet. */
private val DefaultDueTime: LocalTime = LocalTime.of(17, 0)

@Composable
fun TodoEditRoute(onClose: () -> Unit, viewModel: TodoEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Saved, or the todo was deleted elsewhere: nothing left to edit.
    LaunchedEffect(state.saved, state.notFound) {
        if (state.saved || state.notFound) onClose()
    }
    TodoEditScreen(
        state = state,
        onClose = onClose,
        actions = TodoEditActions(
            title = viewModel::setTitle,
            useQuickAdd = viewModel::useQuickAdd,
            description = viewModel::setDescription,
            date = viewModel::setDate,
            time = viewModel::setTime,
            endTime = viewModel::setEndTime,
            priority = viewModel::setPriority,
            category = viewModel::setCategory,
            toggleRepeatDay = viewModel::toggleRepeatDay,
            reminderOn = viewModel::setReminderOn,
            reminderAt = viewModel::setReminderAt,
            save = viewModel::save,
            retry = viewModel::retry,
        ),
    )
}

class TodoEditActions(
    val title: (String) -> Unit,
    /** G05 */
    val useQuickAdd: () -> Unit,
    val description: (String) -> Unit,
    val date: (LocalDate?) -> Unit,
    val time: (LocalTime?) -> Unit,
    val endTime: (LocalTime?) -> Unit,
    val priority: (TodoPriority) -> Unit,
    val category: (Long?) -> Unit,
    val toggleRepeatDay: (DayOfWeek) -> Unit,
    val reminderOn: (Boolean) -> Unit,
    val reminderAt: (LocalDateTime) -> Unit,
    val save: () -> Unit,
    val retry: () -> Unit,
)

/** S11. End time is not in the design; it follows the Time field. */
@Composable
fun TodoEditScreen(state: TodoEditState, onClose: () -> Unit, actions: TodoEditActions) {
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showEndPicker by rememberSaveable { mutableStateOf(false) }
    var showReminderDate by rememberSaveable { mutableStateOf(false) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var showNewCategory by rememberSaveable { mutableStateOf(false) }
    var showReminderTime by rememberSaveable { mutableStateOf(false) }
    var saveTaps by remember { mutableIntStateOf(0) }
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
                title = stringResource(if (state.isNew) R.string.todo_new else R.string.todo_edit),
                onClose = close,
            )
        },
        bottomBar = {
            ActionBar {
                if (state.saveFailed) FieldError(stringResource(R.string.error_not_saved), Modifier.padding(bottom = Spacing.x8))
                PrimaryButton(
                    text = stringResource(R.string.todo_save),
                    onClick = { saveTaps++; actions.save() },
                    enabled = !state.loading && !state.saving,
                )
            }
        },
    ) { padding ->
        if (state.loadFailed) {
            LoadFailedBanner(actions.retry, Modifier.padding(padding).padding(horizontal = Spacing.screenMargin))
        } else if (!state.loading) {
            FormBody(
                state = state,
                saveTaps = saveTaps,
                actions = actions,
                onOpenDatePicker = { showDatePicker = true },
                onOpenTimePicker = { showTimePicker = true },
                onOpenEndPicker = { showEndPicker = true },
                onOpenCategories = { showCategories = true },
                onOpenReminderDate = { showReminderDate = true },
                onOpenReminderTime = { showReminderTime = true },
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (showDatePicker) {
        TodoDatePickerDialog(
            // Days before today are greyed out; an overdue todo opens on today.
            selected = state.form.dueDate?.takeIf { it >= state.today } ?: state.today,
            earliest = state.today,
            onPick = { actions.date(it); showDatePicker = false },
            onDismiss = { showDatePicker = false },
            clearLabel = stringResource(R.string.todo_remove_date),
            onClear = state.form.dueDate?.let { { actions.date(null); showDatePicker = false } },
        )
    }
    if (showTimePicker) {
        TodoTimePickerDialog(
            selected = state.form.dueTime ?: DefaultDueTime,
            onPick = { actions.time(it); showTimePicker = false },
            onDismiss = { showTimePicker = false },
            clearLabel = stringResource(R.string.todo_remove_time),
            onClear = state.form.dueTime?.let { { actions.time(null); showTimePicker = false } },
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
    if (showCategories) {
        CategoryPickerSheet(
            categories = state.categories,
            selected = state.form.categoryId,
            onPick = { actions.category(it); showCategories = false },
            onNew = { showCategories = false; showNewCategory = true },
            onDismiss = { showCategories = false },
        )
    }
    if (showNewCategory) {
        CategoryEditSheet(
            category = null,
            onSaved = { actions.category(it); showNewCategory = false },
            onDismiss = { showNewCategory = false },
        )
    }
    val reminderAt = state.form.reminder?.at
    if (showReminderDate && reminderAt != null) {
        TodoDatePickerDialog(
            selected = maxOf(reminderAt.toLocalDate(), state.today),
            earliest = state.today,
            onPick = { actions.reminderAt(it.atTime(reminderAt.toLocalTime())); showReminderDate = false },
            onDismiss = { showReminderDate = false },
        )
    }
    if (showReminderTime && reminderAt != null) {
        TodoTimePickerDialog(
            selected = reminderAt.toLocalTime(),
            onPick = { actions.reminderAt(reminderAt.toLocalDate().atTime(it)); showReminderTime = false },
            onDismiss = { showReminderTime = false },
        )
    }
    if (askDiscard) {
        DiscardDialog(onDiscard = { askDiscard = false; onClose() }, onKeep = { askDiscard = false })
    }
}

@Composable
private fun FormBody(
    state: TodoEditState,
    saveTaps: Int,
    actions: TodoEditActions,
    onOpenDatePicker: () -> Unit,
    onOpenTimePicker: () -> Unit,
    onOpenEndPicker: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenReminderDate: () -> Unit,
    onOpenReminderTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val errors = state.fieldErrors
    // Save sits below the form, so the first error may be scrolled out of view.
    val firstError = remember { BringIntoViewRequester() }
    fun Modifier.showIfFirst(field: TodoFormField) =
        if (errors.keys.minOrNull() == field) bringIntoViewRequester(firstError) else this
    LaunchedEffect(saveTaps) {
        if (saveTaps > 0 && errors.isNotEmpty()) firstError.bringIntoView()
    }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin, vertical = Spacing.x8),
        verticalArrangement = Arrangement.spacedBy(Spacing.x16),
    ) {
        TodoTextField(
            value = form.title,
            onValueChange = actions.title,
            label = stringResource(R.string.todo_title),
            maxLength = TodoDraft.MAX_TITLE_LENGTH,
            placeholder = stringResource(R.string.todo_title_hint),
            error = errors[TodoFormField.Title]?.let { stringResource(it.message) },
            modifier = Modifier.showIfFirst(TodoFormField.Title),
        )
        state.quickAdd?.let {
            Banner(
                text = stringResource(R.string.quick_add_found, formatDue(it.date, it.time, state.today, it.endTime), it.title),
                tone = BannerTone.Info,
                action = stringResource(R.string.quick_add_use),
                onAction = actions.useQuickAdd,
            )
        }
        TodoTextField(
            value = form.description,
            onValueChange = actions.description,
            label = stringResource(R.string.todo_description),
            maxLength = null,
            placeholder = stringResource(R.string.todo_description_hint),
            singleLine = false,
        )
        PriorityChoice(form.priority, actions.priority)
        PickerField(
            icon = R.drawable.ic_folder,
            label = stringResource(R.string.category),
            value = state.category?.name ?: stringResource(R.string.category_none),
            onClick = onOpenCategories,
        )
        PickerField(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.todo_date),
            value = form.dueDate?.let { formatDueDate(it, state.today) } ?: stringResource(R.string.todo_no_date),
            onClick = onOpenDatePicker,
            error = errors[TodoFormField.Date]?.let { stringResource(it.message) },
            modifier = Modifier.showIfFirst(TodoFormField.Date),
        )
        // A time only makes sense on a day, so the field waits for a date (Figma "Picker field / Disabled").
        PickerField(
            icon = R.drawable.ic_clock,
            label = stringResource(R.string.todo_time),
            value = form.dueTime?.let { formatTime(it) } ?: stringResource(R.string.todo_any_time),
            onClick = onOpenTimePicker,
            enabled = form.dueDate != null,
            error = errors[TodoFormField.Time]?.let { stringResource(it.message) },
            modifier = Modifier.showIfFirst(TodoFormField.Time),
        )
        PickerField(
            icon = R.drawable.ic_clock,
            label = stringResource(R.string.todo_end_time),
            value = form.endTime?.let { formatTime(it) } ?: stringResource(R.string.todo_no_end_time),
            onClick = onOpenEndPicker,
            enabled = form.dueTime != null,
            error = errors[TodoFormField.EndTime]?.let { stringResource(it.message) },
            modifier = Modifier.showIfFirst(TodoFormField.EndTime),
        )
        RepeatOnField(
            mask = form.repeatDays,
            weekStart = state.weekStart,
            onToggle = actions.toggleRepeatDay,
            hint = stringResource(if (form.repeatDays == 0) R.string.todo_repeat_none else R.string.todo_repeat_hint),
        )
        ReminderFields(on = form.reminder?.enabled == true, onChange = actions.reminderOn) {
            val at = form.reminder?.at ?: return@ReminderFields
            PickerField(
                icon = R.drawable.ic_calendar,
                label = stringResource(R.string.reminder_date),
                value = formatDueDate(at.toLocalDate(), state.today),
                onClick = onOpenReminderDate,
            )
            PickerField(
                icon = R.drawable.ic_clock,
                label = stringResource(R.string.reminder_time),
                value = formatTime(at.toLocalTime()),
                onClick = onOpenReminderTime,
                error = errors[TodoFormField.Reminder]?.let { stringResource(it.message) },
                modifier = Modifier.showIfFirst(TodoFormField.Reminder),
            )
        }
        Spacer(Modifier.height(Spacing.x8))
    }
}

/** B08 */
@Composable
internal fun PriorityChoice(selected: TodoPriority, onSelect: (TodoPriority) -> Unit) {
    // Highest first, as the list is sorted.
    val levels = TodoPriority.entries.reversed()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
        Text(
            stringResource(R.string.todo_priority),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onBackground,
        )
        SegmentedChoice(
            options = levels.map { stringResource(it.label) },
            selectedIndex = levels.indexOf(selected),
            onSelect = { onSelect(levels[it]) },
        )
    }
}

internal val TodoError.message: Int
    get() = when (this) {
        TodoError.TITLE_EMPTY -> R.string.todo_error_title_empty
        TodoError.TITLE_TOO_LONG -> R.string.todo_error_title_too_long
        TodoError.DATE_IN_PAST -> R.string.todo_error_date_in_past
        TodoError.TIME_IN_PAST -> R.string.todo_error_time_in_past
        TodoError.TIME_WITHOUT_DATE -> R.string.todo_error_time_without_date
        TodoError.END_WITHOUT_TIME -> R.string.todo_error_end_without_time
        TodoError.END_NOT_AFTER_START -> R.string.todo_error_end_not_after_start
        TodoError.REPEAT_WITHOUT_DATE -> R.string.todo_error_time_without_date
        TodoError.REMINDER_IN_PAST -> R.string.todo_error_reminder_in_past
        TodoError.REMINDER_AFTER_DEADLINE -> R.string.todo_error_reminder_after_deadline
        TodoError.NOT_FOUND -> R.string.error_generic
    }
