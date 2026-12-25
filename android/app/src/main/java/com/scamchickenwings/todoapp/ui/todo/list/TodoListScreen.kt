package com.scamchickenwings.todoapp.ui.todo.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.FilterChip
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.TodoCheckState
import com.scamchickenwings.todoapp.ui.components.TodoRow
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.todo.deadlineTag
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.sectionTitle
import com.scamchickenwings.todoapp.ui.todo.sectionTrailing
import java.time.LocalDate
import kotlinx.coroutines.flow.distinctUntilChanged

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

/** On All, the Overdue group shows its oldest few; "Show all N overdue" opens the Overdue filter. */
private const val OVERDUE_PREVIEW = 3

/** Load the Done history's previous month when this few items are left below the screen. */
private const val LOAD_AHEAD = 4

class TodoListActions(
    val onAddTodo: () -> Unit,
    val onOpenTodo: (Long) -> Unit,
    val onToggleDone: (TodoListItem) -> Unit,
    val onFilter: (TodoFilter) -> Unit,
    val onLoadEarlier: () -> Unit,
    val onOpenDayPicker: () -> Unit,
    val onBackToLatest: () -> Unit,
)

@Composable
fun TodoListRoute(
    onAddTodo: () -> Unit,
    onOpenTodo: (Long) -> Unit,
    viewModel: TodoListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker by viewModel.dayPicker.collectAsStateWithLifecycle()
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
        actions = TodoListActions(
            onAddTodo = onAddTodo,
            onOpenTodo = onOpenTodo,
            onToggleDone = viewModel::toggleDone,
            onFilter = viewModel::selectFilter,
            onLoadEarlier = viewModel::loadEarlier,
            onOpenDayPicker = viewModel::openDayPicker,
            onBackToLatest = viewModel::backToLatest,
        ),
    )
    picker?.let {
        DayPickerSheet(
            state = it,
            onPick = viewModel::jumpTo,
            onPrevious = viewModel::previousMonth,
            onNext = viewModel::nextMonth,
            onDismiss = viewModel::closeDayPicker,
        )
    }
}

/**
 * S04 Todos: the filter chips (B10), then the groups. All groups by deadline (a day each for a week,
 * then by month) and shows only the oldest overdue todos; Done is the history by the day each todo
 * was done, with "Jump to a day". Sort (B11) and search (B09) are later steps, and rows have no
 * priority tag (B08) or repeat icon (B13) yet.
 */
@Composable
fun TodoListScreen(state: TodoListState, snackbar: SnackbarHostState, actions: TodoListActions) {
    val listState = rememberLazyListState()
    val loaded = state as? TodoListState.Loaded

    // Done loads a month at a time: near the end, ask for the month before. Restarting after each
    // load asks again while the end is still on screen, e.g. after a month with nothing done.
    LaunchedEffect(listState, loaded?.canLoadEarlier, loaded?.loadedFrom) {
        if (loaded?.canLoadEarlier != true) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - LOAD_AHEAD
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) actions.onLoadEarlier() }
    }
    // A new filter or day starts at the top.
    LaunchedEffect(loaded?.filter, loaded?.jumpedTo) { listState.scrollToItem(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars and the bottom bar.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            AddButton(
                label = stringResource(R.string.todo_add),
                description = stringResource(R.string.todo_add_description),
                onClick = actions.onAddTodo,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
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
                is TodoListState.Loaded -> loadedList(state, actions)
            }
        }
    }
}

private fun LazyListScope.loadedList(state: TodoListState.Loaded, actions: TodoListActions) {
    item(key = "filters") { Filters(state.filter, actions) }
    state.jumpedTo?.let { day ->
        item(key = "jumped") {
            Banner(
                text = stringResource(R.string.todo_showing_day, formatDueDate(day, state.today)),
                tone = BannerTone.Info,
                action = stringResource(R.string.todo_back_to_latest),
                onAction = actions.onBackToLatest,
            )
        }
    }
    if (state.sections.isEmpty()) {
        item(key = "empty-${state.filter}-${state.jumpedTo}") { FilterEmptyState(state) }
        return
    }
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
        val collapse = state.filter == TodoFilter.All &&
            section.key == TodoSectionKey.Overdue &&
            section.items.size > OVERDUE_PREVIEW
        val shown = if (collapse) section.items.take(OVERDUE_PREVIEW) else section.items
        items(shown, key = { it.todo.id }) { item ->
            TodoListRow(item, state.today, actions, Modifier.animateItem())
        }
        if (collapse) {
            item(key = "show-all-overdue") {
                val count = section.items.size
                TextActionButton(
                    text = pluralStringResource(R.plurals.todo_show_all_overdue, count, count),
                    onClick = { actions.onFilter(TodoFilter.Overdue) },
                    // Lines up with the section headers' text.
                    modifier = Modifier.animateItem().padding(start = Spacing.x16),
                )
            }
        }
    }
}

@Composable
private fun Filters(selected: TodoFilter, actions: TodoListActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            TodoFilter.entries.forEach { filter ->
                FilterChip(
                    label = stringResource(filter.label()),
                    selected = filter == selected,
                    onClick = { actions.onFilter(filter) },
                )
            }
        }
        // The design's Sort button (B11, P08) is not built yet; on Done its place holds the calendar.
        if (selected == TodoFilter.Done) {
            IconButton(onClick = actions.onOpenDayPicker) {
                Icon(
                    painterResource(R.drawable.ic_calendar),
                    contentDescription = stringResource(R.string.todo_jump_to_day),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        } else {
            Spacer(Modifier.size(Spacing.minTouchTarget))
        }
    }
}

private fun TodoFilter.label(): Int = when (this) {
    TodoFilter.All -> R.string.todo_filter_all
    TodoFilter.Today -> R.string.todo_filter_today
    TodoFilter.Overdue -> R.string.todo_filter_overdue
    TodoFilter.Done -> R.string.todo_filter_done
}

@Composable
private fun FilterEmptyState(state: TodoListState.Loaded) {
    val day = state.jumpedTo
    val (title, body) = when {
        day != null -> stringResource(R.string.todos_day_empty_title, formatDueDate(day, state.today)) to
            stringResource(R.string.todos_day_empty_body)
        state.filter == TodoFilter.Today -> stringResource(R.string.todos_today_empty_title) to
            stringResource(R.string.todos_today_empty_body)
        state.filter == TodoFilter.Overdue -> stringResource(R.string.todos_overdue_empty_title) to
            stringResource(R.string.todos_overdue_empty_body)
        state.filter == TodoFilter.Done -> stringResource(R.string.todos_done_empty_title) to
            stringResource(R.string.todos_done_empty_body)
        else -> stringResource(R.string.todos_empty_title) to stringResource(R.string.todos_empty_body)
    }
    EmptyState(title = title, body = body)
}

@Composable
private fun TodoListRow(item: TodoListItem, today: LocalDate, actions: TodoListActions, modifier: Modifier = Modifier) {
    val tag = deadlineTag(item, today)
    TodoRow(
        title = item.todo.title,
        check = when (item.status) {
            TodoStatus.OPEN -> TodoCheckState.Open
            TodoStatus.OVERDUE -> TodoCheckState.Overdue
            TodoStatus.DONE -> TodoCheckState.Done
        },
        onClick = { actions.onOpenTodo(item.todo.id) },
        onToggle = { actions.onToggleDone(item) },
        meta = tag?.let { (text, tone) -> { DeadlineTag(text, tone) } },
        modifier = modifier,
    )
}
