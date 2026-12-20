package com.scamchickenwings.todoapp.ui.todo.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TodoCheckState
import com.scamchickenwings.todoapp.ui.components.TodoRow
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.todo.deadlineTag
import com.scamchickenwings.todoapp.ui.todo.sectionTitle
import com.scamchickenwings.todoapp.ui.todo.sectionTrailing
import java.time.LocalDate

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

@Composable
fun TodoListRoute(
    onAddTodo: () -> Unit,
    onOpenTodo: (Long) -> Unit,
    viewModel: TodoListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val duration = context.snackbarDuration()
            when (event) {
                is TodoListEvent.Done -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.todo_marked_done, event.title),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDone(event.todoId)
                }
                TodoListEvent.Reopened ->
                    snackbar.showSnackbar(resources.getString(R.string.todo_marked_not_done), duration = duration)
                TodoListEvent.Failed ->
                    snackbar.showSnackbar(resources.getString(R.string.error_generic), duration = duration)
            }
        }
    }

    TodoListScreen(
        state = state,
        snackbar = snackbar,
        onAddTodo = onAddTodo,
        onOpenTodo = onOpenTodo,
        onToggleDone = viewModel::toggleDone,
    )
}

/**
 * S04 Todos, grouped by date. The design's filter chips (B10), sort (B11, P08) and search (B09) are
 * later steps, so this is the "All" view without them; rows have no priority tag (B08) or repeat
 * icon (B13) yet.
 */
@Composable
fun TodoListScreen(
    state: TodoListState,
    snackbar: SnackbarHostState,
    onAddTodo: () -> Unit,
    onOpenTodo: (Long) -> Unit,
    onToggleDone: (TodoListItem) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars and the bottom bar.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            AddButton(
                label = stringResource(R.string.todo_add),
                description = stringResource(R.string.todo_add_description),
                onClick = onAddTodo,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = Spacing.screenMargin,
                end = Spacing.screenMargin,
                bottom = ListEndPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            item(key = "title") { RootTopBar(title = stringResource(R.string.nav_todos)) }
            when (state) {
                // Room answers within a frame; a blank list avoids a spinner flash.
                TodoListState.Loading -> Unit
                TodoListState.Failed -> item(key = "failed") {
                    EmptyState(
                        title = stringResource(R.string.nav_todos),
                        body = stringResource(R.string.error_generic),
                    )
                }
                is TodoListState.Loaded ->
                    if (state.sections.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.todos_empty_title),
                                body = stringResource(R.string.todos_empty_body),
                            )
                        }
                    } else {
                        state.sections.forEachIndexed { index, section ->
                            item(key = "header-${section.key}") {
                                SectionHeader(
                                    title = sectionTitle(section.key, state.today),
                                    trailing = sectionTrailing(section, state.today),
                                    // Groups sit 24 dp apart; the list's own gap gives the first 8.
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(top = if (index == 0) 0.dp else Spacing.betweenSections - Spacing.betweenCards),
                                )
                            }
                            items(section.items, key = { it.todo.id }) { item ->
                                TodoListRow(item, state.today, onOpenTodo, onToggleDone, Modifier.animateItem())
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun TodoListRow(
    item: TodoListItem,
    today: LocalDate,
    onOpenTodo: (Long) -> Unit,
    onToggleDone: (TodoListItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = deadlineTag(item, today)
    TodoRow(
        title = item.todo.title,
        check = when (item.status) {
            TodoStatus.OPEN -> TodoCheckState.Open
            TodoStatus.OVERDUE -> TodoCheckState.Overdue
            TodoStatus.DONE -> TodoCheckState.Done
        },
        onClick = { onOpenTodo(item.todo.id) },
        onToggle = { onToggleDone(item) },
        onClickLabel = stringResource(R.string.action_edit),
        meta = tag?.let { (text, tone) -> { DeadlineTag(text, tone) } },
        modifier = modifier,
    )
}
