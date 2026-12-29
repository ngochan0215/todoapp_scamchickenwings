package com.scamchickenwings.todoapp.ui.todo.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.FocusRow
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.MoreMenu
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.daysText
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.formatDeadline
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.label
import java.time.LocalDate

@Composable
fun TodoDetailRoute(onBack: () -> Unit, onEdit: (Long) -> Unit, onFocus: (Long) -> Unit, viewModel: TodoDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is TodoDetailEvent.NextAdded -> resources.getString(
                    R.string.todo_next_added,
                    formatDueDate(event.due, LocalDate.now(), resources.configuration.locales[0]),
                )
                TodoDetailEvent.Failed -> resources.getString(R.string.error_generic)
            }
            snackbar.showSnackbar(message, duration = context.snackbarDuration())
        }
    }
    // Deleted here, or gone while the screen was open: nothing left to show.
    LaunchedEffect(state is TodoDetailState.Gone) {
        if (state is TodoDetailState.Gone) onBack()
    }

    TodoDetailScreen(
        state = state,
        snackbar = snackbar,
        actions = TodoDetailActions(
            back = onBack,
            retry = viewModel::retry,
            edit = { (state as? TodoDetailState.Loaded)?.let { onEdit(it.todo.id) } },
            focus = { (state as? TodoDetailState.Loaded)?.let { onFocus(it.todo.id) } },
            delete = viewModel::delete,
            setDone = viewModel::setDone,
        ),
    )
}

class TodoDetailActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val edit: () -> Unit,
    /** G04 */
    val focus: () -> Unit,
    val delete: () -> Unit,
    val setDone: (Boolean) -> Unit,
)

/**
 * S10 Todo detail: the deadline, priority (B08), category (B15), repeat days (B13), reminder and
 * description in one card.
 */
@Composable
fun TodoDetailScreen(state: TodoDetailState, snackbar: SnackbarHostState, actions: TodoDetailActions) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val loaded = state as? TodoDetailState.Loaded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(onBack = actions.back) {
                if (loaded != null) MoreMenu(onEdit = actions.edit, onDelete = { confirmDelete = true })
            }
        },
        bottomBar = {
            when {
                loaded == null -> Unit
                loaded.todo.isDone -> ActionBar {
                    SecondaryButton(stringResource(R.string.todo_mark_not_done), onClick = { actions.setDone(false) })
                }
                else -> ActionBar {
                    PrimaryButton(stringResource(R.string.todo_mark_done), onClick = { actions.setDone(true) })
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                TodoDetailState.Loading, TodoDetailState.Gone -> Unit
                TodoDetailState.Failed -> LoadFailedBanner(actions.retry, Modifier.padding(horizontal = Spacing.screenMargin))
                is TodoDetailState.Loaded -> DetailBody(state, actions.focus)
            }
        }
    }

    if (confirmDelete && loaded != null) {
        DangerDialog(
            title = stringResource(R.string.todo_delete_title),
            body = stringResource(R.string.todo_delete_body, loaded.todo.title),
            confirm = stringResource(R.string.todo_delete_confirm),
            onConfirm = {
                confirmDelete = false
                actions.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DetailBody(state: TodoDetailState.Loaded, onFocus: () -> Unit) {
    val todo = state.todo
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(top = Spacing.x8, bottom = Spacing.x24),
        verticalArrangement = Arrangement.spacedBy(Spacing.x16),
    ) {
        Text(
            todo.title,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
            style = TodoTheme.type.headingScreen,
            color = MaterialTheme.colorScheme.onBackground,
        )

        val doneAt = state.doneAt
        when {
            doneAt != null -> Banner(
                text = if (doneAt.toLocalDate() == state.today) {
                    stringResource(R.string.todo_done_today_banner, formatTime(doneAt.toLocalTime()))
                } else {
                    stringResource(
                        R.string.todo_done_on_banner,
                        formatDueDate(doneAt.toLocalDate(), state.today),
                        formatTime(doneAt.toLocalTime()),
                    )
                },
                tone = BannerTone.Info,
            )
            state.overdue && todo.dueDate != null -> Banner(
                text = stringResource(R.string.todo_overdue_banner, formatDeadline(todo.dueDate, todo.deadlineTime, state.today)),
                tone = BannerTone.Overdue,
            )
        }

        Column(Modifier.detailCard()) {
            DetailRow(
                icon = R.drawable.ic_calendar,
                label = stringResource(R.string.todo_deadline),
                value = todo.dueDate?.let { formatDeadline(it, todo.dueTime, state.today, todo.endTime) }
                    ?: stringResource(R.string.todo_section_no_deadline),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DetailRow(R.drawable.ic_flag, stringResource(R.string.todo_priority), stringResource(todo.priority.label))
            state.category?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailRow(HabitIcon.fromKey(it.icon).drawable, stringResource(R.string.category), it.name)
            }
            todo.repeatDaysMask?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailRow(R.drawable.ic_repeat, stringResource(R.string.habit_repeat_on), daysText(it))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DetailRow(
                icon = R.drawable.ic_bell,
                label = stringResource(R.string.reminder),
                value = state.remindAt?.let { formatDeadline(it.toLocalDate(), it.toLocalTime(), state.today) }
                    ?: stringResource(R.string.reminder_none),
            )
            todo.description?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailRow(icon = R.drawable.ic_notebook_pen, label = stringResource(R.string.todo_details_description), value = it)
            }
        }

        if (!todo.isDone) FocusRow(onFocus)
    }
}

/** One line of S10's details card: icon, small label, then the value. */
@Composable
private fun DetailRow(icon: Int, label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.x16, vertical = Spacing.x12)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
            Text(label, style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = TodoTheme.type.bodyDefault, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
