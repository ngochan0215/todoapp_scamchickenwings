package com.scamchickenwings.todoapp.ui.focus

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.FocusTarget
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.util.Locale

@Composable
fun FocusRoute(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: FocusViewModel = hiltViewModel(),
    reminders: ReminderStatusViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status by reminders.status.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LifecycleResumeEffect(reminders) {
        reminders.recheck()
        onPauseOrDispose {}
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                FocusEvent.CHECKED_IN -> R.string.focus_checked_in
                FocusEvent.TODO_DONE -> R.string.focus_todo_done
                FocusEvent.FAILED -> R.string.error_generic
            }
            snackbar.showSnackbar(resources.getString(message), duration = context.snackbarDuration())
        }
    }
    LaunchedEffect(state is FocusState.Gone) {
        if (state is FocusState.Gone) onBack()
    }
    FocusScreen(
        state = state,
        warning = status?.let {
            when {
                !it.notificationsAllowed -> R.string.focus_notifications_off
                !it.exactAlarmsAllowed -> R.string.focus_may_be_late
                else -> null
            }
        },
        snackbar = snackbar,
        actions = FocusActions(
            back = onBack,
            retry = viewModel::retry,
            minutes = viewModel::setMinutes,
            start = viewModel::start,
            pause = viewModel::pause,
            resume = viewModel::resume,
            stop = viewModel::stop,
            startBreak = viewModel::startBreak,
            startAgain = viewModel::startAgain,
            complete = viewModel::complete,
            openPermissions = onOpenPermissions,
        ),
    )
}

class FocusActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val minutes: (Int) -> Unit,
    val start: () -> Unit,
    val pause: () -> Unit,
    val resume: () -> Unit,
    val stop: () -> Unit,
    val startBreak: () -> Unit,
    val startAgain: () -> Unit,
    val complete: () -> Unit,
    val openPermissions: () -> Unit,
)

/** G04. Not drawn in Figma; it follows the card and action bar of S07. [warning]: what the phone does not allow. */
@Composable
fun FocusScreen(state: FocusState, @StringRes warning: Int?, snackbar: SnackbarHostState, actions: FocusActions) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = actions.back, title = stringResource(R.string.focus_title)) },
        bottomBar = {
            when (state) {
                is FocusState.Setup -> ActionBar { PrimaryButton(stringResource(R.string.focus_start), onClick = actions.start) }
                is FocusState.On -> SessionBar(state, actions)
                else -> Unit
            }
        },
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
            if (warning != null && (state is FocusState.Setup || state is FocusState.On)) {
                Banner(
                    text = stringResource(warning),
                    tone = BannerTone.Warning,
                    action = stringResource(R.string.focus_turn_on),
                    onAction = actions.openPermissions,
                )
            }
            when (state) {
                FocusState.Loading, FocusState.Gone -> Unit
                FocusState.Failed -> LoadFailedBanner(actions.retry)
                is FocusState.Setup -> SetupBody(state, actions)
                is FocusState.On -> SessionBody(state)
            }
        }
    }
}

@Composable
private fun TargetName(name: String) {
    Text(
        name,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
        style = TodoTheme.type.headingScreen,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun Support(text: String) {
    Text(text, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SetupBody(state: FocusState.Setup, actions: FocusActions) {
    TargetName(state.target.name)
    ClockCard(state.minutes * 60_000L, status = null, progress = null)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
        Text(
            stringResource(R.string.focus_length),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onBackground,
        )
        SegmentedChoice(
            options = FocusSession.LENGTHS.map { stringResource(R.string.focus_minutes, it) },
            selectedIndex = FocusSession.LENGTHS.indexOf(state.minutes),
            onSelect = { actions.minutes(FocusSession.LENGTHS[it]) },
        )
    }
    if (state.countsOne) Support(stringResource(R.string.focus_counts_one))
    Support(stringResource(R.string.focus_break_after, FocusSession.breakFor(state.minutes)))
}

@Composable
private fun SessionBody(state: FocusState.On) {
    val session = state.session
    if (state.otherAsked) Banner(stringResource(R.string.focus_other_running), BannerTone.Info)
    TargetName(session.target.name)
    ClockCard(
        leftMs = state.leftMs,
        status = stringResource(
            when {
                session.phase == FocusPhase.FOCUS_OVER -> R.string.focus_time_up
                session.phase == FocusPhase.BREAK_OVER -> R.string.focus_break_up
                session.isPaused -> R.string.focus_paused
                session.phase == FocusPhase.BREAK -> R.string.focus_on_break
                else -> R.string.focus_running
            },
        ),
        progress = 1f - state.leftMs.toFloat() / session.phaseMs,
    )
    if (session.count != null && session.targetCount != null) {
        Banner(stringResource(R.string.focus_counted, session.count, session.targetCount), BannerTone.Info)
    }
}

/** The time left, big, in the card the other detail screens use. */
@Composable
private fun ClockCard(leftMs: Long, status: String?, progress: Float?) {
    // Rounded up, so it starts at 25:00 and reaches 0:00 when the time is up.
    val seconds = (leftMs + 999) / 1000
    val clock = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    val spoken = stringResource(R.string.focus_left_spoken, clock)
    Column(
        Modifier.detailCard().padding(Spacing.x24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        if (status != null) Text(status, style = TodoTheme.type.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            clock,
            modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
            style = TodoTheme.type.displayDay,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                color = TodoTheme.colors.scheduleFg,
                trackColor = TodoTheme.colors.sunken,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun SessionBar(state: FocusState.On, actions: FocusActions) {
    val session = state.session
    ActionBar {
        when {
            session.isRunning -> PrimaryButton(stringResource(R.string.focus_pause), onClick = actions.pause)
            session.isPaused -> PrimaryButton(stringResource(R.string.focus_resume), onClick = actions.resume)
            else -> OverButtons(state, actions)
        }
        val over = session.phase == FocusPhase.FOCUS_OVER || session.phase == FocusPhase.BREAK_OVER
        TextActionButton(
            stringResource(if (over) R.string.focus_finish else R.string.focus_stop),
            onClick = actions.stop,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

/** When the time is up: check in or mark done if that is still open, then a break or another session. */
@Composable
private fun OverButtons(state: FocusState.On, actions: FocusActions) {
    val session = state.session
    val (next, onNext) = if (session.phase == FocusPhase.FOCUS_OVER) {
        stringResource(R.string.focus_start_break, session.breakMinutes) to actions.startBreak
    } else {
        stringResource(R.string.focus_again) to actions.startAgain
    }
    if (state.canComplete) {
        PrimaryButton(
            stringResource(
                if (session.target.kind == FocusTarget.Kind.HABIT) R.string.habit_check_in_today else R.string.todo_mark_done,
            ),
            onClick = actions.complete,
        )
        SecondaryButton(next, onClick = onNext)
    } else {
        PrimaryButton(next, onClick = onNext)
    }
}
