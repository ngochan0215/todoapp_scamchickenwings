package com.scamchickenwings.todoapp.ui.settings.calendar

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.CalendarActivity
import com.scamchickenwings.todoapp.domain.model.CalendarProblem
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.DeadlineTone
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

@Composable
fun GoogleCalendarRoute(onBack: () -> Unit, viewModel: GoogleCalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    val calendarName = stringResource(R.string.calendar_name)
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        // Null data: the user went back without answering
        if (result.data != null) viewModel.onConsent(result.data, calendarName)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is GoogleCalendarEvent.AskConsent -> {
                    consent.launch(IntentSenderRequest.Builder(event.consent.intentSender).build())
                    return@collect
                }
                GoogleCalendarEvent.ConnectFailed -> R.string.calendar_connect_failed
                GoogleCalendarEvent.DisconnectFailed -> R.string.calendar_disconnect_failed
            }
            snackbar.showSnackbar(resources.getString(message), duration = context.snackbarDuration())
        }
    }
    GoogleCalendarScreen(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onConnect = { viewModel.connect(calendarName) },
        onRetry = viewModel::retry,
        onDisconnect = viewModel::disconnect,
    )
}

/**
 * S17 (G06): connect and disconnect Google Calendar, and how the last sync went. Not drawn in Figma
 * yet; it follows S13 Permissions (status cards) and S14 Backup and restore.
 */
@Composable
fun GoogleCalendarScreen(
    state: GoogleCalendarUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onRetry: () -> Unit,
    onDisconnect: (deleteCalendar: Boolean) -> Unit,
) {
    var askDisconnect by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = onBack, title = stringResource(R.string.calendar_title)) },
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
            when (val status = state.status) {
                null -> Unit
                CalendarStatus.NotConnected -> NotConnected(state.busy, onConnect)
                is CalendarStatus.Connected ->
                    Connected(status, state.busy, onConnect, onRetry, onDisconnect = { askDisconnect = true })
            }
        }
    }

    if (askDisconnect) {
        DisconnectDialog(
            onConfirm = { deleteCalendar ->
                askDisconnect = false
                onDisconnect(deleteCalendar)
            },
            onDismiss = { askDisconnect = false },
        )
    }
}

@Composable
private fun NotConnected(busy: Boolean, onConnect: () -> Unit) {
    Column(
        Modifier.detailCard().padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Text(
            stringResource(R.string.calendar_off_title),
            modifier = Modifier.semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onSurface,
        )
        SupportText(stringResource(R.string.calendar_off_body, stringResource(R.string.calendar_name)))
        SupportText(stringResource(R.string.calendar_off_privacy))
        PrimaryButton(
            stringResource(if (busy) R.string.calendar_connecting else R.string.calendar_connect),
            onClick = onConnect,
            enabled = !busy,
        )
    }
    SupportText(stringResource(R.string.calendar_one_way))
}

@Composable
private fun Connected(
    status: CalendarStatus.Connected,
    busy: Boolean,
    onConnect: () -> Unit,
    onRetry: () -> Unit,
    onDisconnect: () -> Unit,
) {
    // While sending or offline the last problem may already be out of date
    val problem = status.problem.takeIf { status.activity == CalendarActivity.IDLE }
    if (problem != null) {
        val reconnect = problem != CalendarProblem.FAILED
        Banner(
            text = stringResource(
                when (problem) {
                    CalendarProblem.PERMISSION -> R.string.calendar_problem_permission
                    CalendarProblem.CALENDAR_DELETED -> R.string.calendar_problem_deleted
                    CalendarProblem.FAILED -> R.string.calendar_problem_failed
                },
            ),
            tone = BannerTone.Warning,
            action = stringResource(if (reconnect) R.string.calendar_reconnect else R.string.action_try_again),
            onAction = if (reconnect) onConnect else onRetry,
        )
    }
    Column(
        Modifier.detailCard().padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        ) {
            Icon(
                painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(R.string.calendar_connected_title, stringResource(R.string.calendar_name)),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = TodoTheme.type.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            when {
                status.activity == CalendarActivity.SYNCING ->
                    DeadlineTag(stringResource(R.string.calendar_syncing), DeadlineTone.Today)
                status.activity == CalendarActivity.OFFLINE ->
                    DeadlineTag(stringResource(R.string.calendar_offline), DeadlineTone.Today)
                problem != null -> DeadlineTag(stringResource(R.string.calendar_paused), DeadlineTone.Overdue)
                else -> DeadlineTag(stringResource(R.string.calendar_up_to_date), DeadlineTone.Done)
            }
        }
        SupportText(
            when {
                status.activity == CalendarActivity.OFFLINE -> stringResource(R.string.calendar_offline_body)
                status.lastSyncedAt == null -> stringResource(R.string.calendar_never_synced)
                else -> stringResource(R.string.calendar_last_synced, formatMoment(status.lastSyncedAt))
            },
        )
        SecondaryButton(stringResource(R.string.calendar_disconnect), onClick = onDisconnect, enabled = !busy)
    }
    SupportText(stringResource(R.string.calendar_one_way))
}

@Composable
private fun SupportText(text: String) {
    Text(text, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Dialog "Confirm". The calendar stays unless the user ticks the box, because deleting can't be undone. */
@Composable
private fun DisconnectDialog(onConfirm: (deleteCalendar: Boolean) -> Unit, onDismiss: () -> Unit) {
    var deleteCalendar by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calendar_disconnect_title), style = TodoTheme.type.headingSection) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
                Text(stringResource(R.string.calendar_disconnect_body), style = TodoTheme.type.bodyDefault)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.minTouchTarget)
                        .toggleable(deleteCalendar, role = Role.Checkbox, onValueChange = { deleteCalendar = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
                ) {
                    Checkbox(checked = deleteCalendar, onCheckedChange = null)
                    Text(
                        stringResource(R.string.calendar_disconnect_delete, stringResource(R.string.calendar_name)),
                        style = TodoTheme.type.bodyDefault,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(deleteCalendar) }) {
                Text(
                    stringResource(R.string.calendar_disconnect),
                    style = TodoTheme.type.labelLarge,
                    color = if (deleteCalendar) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = TodoTheme.type.labelLarge)
            }
        },
    )
}

/** "25 Dec, 14:05" in the phone's language and 12 or 24 hour setting. */
@Composable
private fun formatMoment(millis: Long): String = DateUtils.formatDateTime(
    LocalContext.current,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
)
