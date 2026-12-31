package com.scamchickenwings.todoapp.ui.habit.rest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.BreakError
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.TodoDatePickerDialog
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.formatDate
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun HabitBreakRoute(onBack: () -> Unit, viewModel: HabitBreakViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                HabitBreakEvent.SAVED -> R.string.break_saved
                HabitBreakEvent.ENDED -> R.string.break_ended
                HabitBreakEvent.CALLED_OFF -> R.string.break_called_off
                HabitBreakEvent.FAILED -> R.string.error_not_saved
            }
            snackbar.showSnackbar(resources.getString(message), duration = context.snackbarDuration())
        }
    }
    HabitBreakScreen(
        state = state,
        snackbar = snackbar,
        actions = HabitBreakActions(
            back = onBack,
            retry = viewModel::retry,
            start = viewModel::setStart,
            end = viewModel::setEnd,
            use = viewModel::use,
            save = viewModel::save,
            endBreak = viewModel::end,
        ),
    )
}

class HabitBreakActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val start: (LocalDate) -> Unit,
    val end: (LocalDate) -> Unit,
    val use: (HabitBreak) -> Unit,
    val save: () -> Unit,
    val endBreak: () -> Unit,
)

private enum class BreakPicker { Start, End }

/** G03. Not drawn in Figma; it follows the date fields of S08 and the action bar of S07. */
@Composable
fun HabitBreakScreen(state: HabitBreakState, snackbar: SnackbarHostState, actions: HabitBreakActions) {
    var picker by rememberSaveable { mutableStateOf<BreakPicker?>(null) }
    val loaded = state as? HabitBreakState.Loaded
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = actions.back, title = stringResource(R.string.break_title)) },
        bottomBar = { if (loaded != null) BreakBar(loaded, actions) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(top = Spacing.x8, bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            when (state) {
                HabitBreakState.Loading -> Unit
                HabitBreakState.Failed -> LoadFailedBanner(actions.retry)
                is HabitBreakState.Loaded -> BreakBody(state, actions, onPick = { picker = it })
            }
        }
    }
    if (loaded == null) return
    when (picker) {
        null -> Unit
        BreakPicker.Start -> TodoDatePickerDialog(
            selected = maxOf(loaded.form.start, loaded.today),
            earliest = loaded.today,
            onPick = { actions.start(it); picker = null },
            onDismiss = { picker = null },
        )
        BreakPicker.End -> maxOf(loaded.form.start, loaded.today).let { earliest ->
            TodoDatePickerDialog(
                selected = maxOf(loaded.form.end, earliest),
                earliest = earliest,
                onPick = { actions.end(it); picker = null },
                onDismiss = { picker = null },
            )
        }
    }
}

@Composable
private fun BreakBody(state: HabitBreakState.Loaded, actions: HabitBreakActions, onPick: (BreakPicker) -> Unit) {
    val support = TodoTheme.type.bodySmall
    state.saved?.let { Banner(breakStatus(it, state.today), BannerTone.Info) }
    Text(stringResource(R.string.break_intro), style = support, color = MaterialTheme.colorScheme.onSurfaceVariant)
    state.tet?.let {
        Banner(
            text = stringResource(R.string.break_tet, breakRange(it)),
            tone = BannerTone.Info,
            action = stringResource(R.string.break_use),
            onAction = { actions.use(it) },
        )
    }
    Column {
        PickerField(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.break_first_day),
            value = formatDate(state.form.start),
            onClick = { onPick(BreakPicker.Start) },
            // Days off that are over stay days off.
            enabled = !state.underWay || state.form.start == state.today,
            error = if (BreakError.START_IN_PAST in state.errors) stringResource(R.string.break_error_start_in_past) else null,
        )
        PickerField(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.break_last_day),
            value = formatDate(state.form.end),
            onClick = { onPick(BreakPicker.End) },
            error = when {
                BreakError.END_BEFORE_START in state.errors -> stringResource(R.string.break_error_end)
                BreakError.END_IN_PAST in state.errors -> stringResource(R.string.break_error_end_in_past)
                BreakError.TOO_LONG in state.errors -> stringResource(R.string.break_error_too_long, HabitBreak.MAX_DAYS)
                else -> null
            },
        )
    }
    val days = ChronoUnit.DAYS.between(state.form.start, state.form.end).toInt() + 1
    if (days > 0) {
        Text(
            pluralStringResource(R.plurals.break_length, days, days),
            style = support,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BreakBar(state: HabitBreakState.Loaded, actions: HabitBreakActions) {
    ActionBar {
        PrimaryButton(
            stringResource(
                when {
                    state.saved != null -> R.string.break_save
                    state.form.start > state.today -> R.string.break_plan
                    else -> R.string.break_start
                },
            ),
            onClick = actions.save,
            enabled = state.canSave && state.errors.isEmpty(),
        )
        if (state.saved != null) {
            TextActionButton(
                stringResource(if (state.underWay) R.string.break_end_now else R.string.break_call_off),
                onClick = actions.endBreak,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

/** "5 Feb 2027 – 10 Feb 2027", or one date for a single day. */
@Composable
fun breakRange(rest: HabitBreak): String =
    if (rest.start == rest.end) formatDate(rest.start)
    else stringResource(R.string.break_range, formatDate(rest.start), formatDate(rest.end))

@Composable
fun breakStatus(rest: HabitBreak, today: LocalDate): String =
    if (today in rest) stringResource(R.string.break_on_until, formatDate(rest.end))
    else stringResource(R.string.break_planned, breakRange(rest))
