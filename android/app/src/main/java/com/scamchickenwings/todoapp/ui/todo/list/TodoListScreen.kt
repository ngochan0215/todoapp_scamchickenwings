package com.scamchickenwings.todoapp.ui.todo.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.FilterChip
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SearchField
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.todo.TodoItemRow
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.sectionTitle
import com.scamchickenwings.todoapp.ui.todo.sectionTrailing
import com.scamchickenwings.todoapp.ui.todo.todoDoneMessage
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
    val onRetry: () -> Unit,
    val onOpenTodo: (Long) -> Unit,
    val onOpenCategories: () -> Unit,
    /** H01; null when the app was built without a planner server. */
    val onOpenPlanner: (() -> Unit)?,
    val onToggleDone: (TodoListItem) -> Unit,
    val onFilter: (TodoFilter) -> Unit,
    val onLoadEarlier: () -> Unit,
    val onOpenDayPicker: () -> Unit,
    val onBackToLatest: () -> Unit,
    val onSort: (TodoSort) -> Unit,
    /** B09: the search field's text; null closes it. */
    val onSearch: (String?) -> Unit,
)

@Composable
fun TodoListRoute(
    onAddTodo: () -> Unit,
    onOpenTodo: (Long) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenPlanner: (() -> Unit)?,
    viewModel: TodoListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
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
                        message = resources.todoDoneMessage(event.title, event.next),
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
        query = query,
        snackbar = snackbar,
        actions = TodoListActions(
            onAddTodo = onAddTodo,
            onRetry = viewModel::retry,
            onOpenTodo = onOpenTodo,
            onOpenCategories = onOpenCategories,
            onOpenPlanner = onOpenPlanner,
            onToggleDone = viewModel::toggleDone,
            onFilter = viewModel::selectFilter,
            onLoadEarlier = viewModel::loadEarlier,
            onOpenDayPicker = viewModel::openDayPicker,
            onBackToLatest = viewModel::backToLatest,
            onSort = viewModel::sortBy,
            onSearch = viewModel::search,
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
 * was done, with "Jump to a day". Sort (B11) opens P08; the search icon turns the title into the search
 * field (B09). [query] is null while that field is closed.
 */
@Composable
fun TodoListScreen(state: TodoListState, query: String?, snackbar: SnackbarHostState, actions: TodoListActions) {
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
    LaunchedEffect(loaded?.filter, loaded?.jumpedTo, loaded?.sort, loaded?.query) { listState.scrollToItem(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars and the bottom bar.
        contentWindowInsets = WindowInsets(0),
        // Above the keyboard, which stays open while a search result is marked done.
        snackbarHost = { SnackbarHost(snackbar, Modifier.imePadding()) },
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
            item(key = "title") {
                if (query == null) {
                    RootTopBar(title = stringResource(R.string.nav_todos)) {
                        actions.onOpenPlanner?.let {
                            IconButton(onClick = it) {
                                Icon(
                                    painterResource(R.drawable.ic_sparkles),
                                    contentDescription = stringResource(R.string.plan_title),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                        IconButton(onClick = actions.onOpenCategories) {
                            Icon(
                                painterResource(R.drawable.ic_folder),
                                contentDescription = stringResource(R.string.categories),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        IconButton(onClick = { actions.onSearch("") }) {
                            Icon(
                                painterResource(R.drawable.ic_search),
                                contentDescription = stringResource(R.string.todo_search),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                } else {
                    SearchField(query, stringResource(R.string.todo_search_hint), actions.onSearch, onClose = { actions.onSearch(null) })
                }
            }
            when (state) {
                // Room answers within a frame; a blank list avoids a spinner flash.
                TodoListState.Loading -> Unit
                TodoListState.Failed -> item(key = "failed") { LoadFailedBanner(actions.onRetry) }
                is TodoListState.Loaded -> loadedList(state, actions)
            }
        }
    }
}

private fun LazyListScope.loadedList(state: TodoListState.Loaded, actions: TodoListActions) {
    item(key = "filters") { Filters(state, actions) }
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
        item(key = "empty-${state.filter}-${state.jumpedTo}") {
            if (state.query.isEmpty()) FilterEmptyState(state) else NoResult(state, actions)
        }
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
            state.query.isEmpty() &&
            section.key == TodoSectionKey.Overdue &&
            section.items.size > OVERDUE_PREVIEW
        val shown = if (collapse) section.items.take(OVERDUE_PREVIEW) else section.items
        items(shown, key = { it.todo.id }) { item ->
            TodoItemRow(
                item = item,
                today = state.today,
                onOpen = { actions.onOpenTodo(item.todo.id) },
                onToggle = { actions.onToggleDone(item) },
                modifier = Modifier.animateItem(),
            )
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
private fun Filters(state: TodoListState.Loaded, actions: TodoListActions) {
    val selected = state.filter
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Scrolls sideways when large fonts make the chips wider than the screen.
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.x8),
        ) {
            TodoFilter.entries.forEach { filter ->
                FilterChip(
                    label = stringResource(filter.label()),
                    selected = filter == selected,
                    onClick = { actions.onFilter(filter) },
                )
            }
        }
        // On Done, always newest first, the calendar takes the place of Sort.
        if (selected == TodoFilter.Done && state.query.isEmpty()) {
            IconButton(onClick = actions.onOpenDayPicker) {
                Icon(
                    painterResource(R.drawable.ic_calendar),
                    contentDescription = stringResource(R.string.todo_jump_to_day),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        } else if (selected != TodoFilter.Done) {
            IconButton(onClick = { sheetOpen = true }) {
                Icon(
                    painterResource(R.drawable.ic_arrow_up_down),
                    contentDescription = stringResource(R.string.todo_sort_by, stringResource(state.sort.label)),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        } else {
            Spacer(Modifier.size(Spacing.minTouchTarget))
        }
    }
    if (sheetOpen) {
        SortSheet(
            selected = state.sort,
            onSelect = { sheetOpen = false; actions.onSort(it) },
            onDismiss = { sheetOpen = false },
        )
    }
}

/** B09: nothing matches; the way out is one tap away. */
@Composable
private fun NoResult(state: TodoListState.Loaded, actions: TodoListActions) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(
            title = stringResource(R.string.todos_no_result_title, state.query),
            body = stringResource(
                if (state.filter == TodoFilter.All) R.string.todos_no_result_body else R.string.todos_no_result_filter_body,
            ),
        )
        TextActionButton(stringResource(R.string.todo_search_clear), onClick = { actions.onSearch(null) })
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
