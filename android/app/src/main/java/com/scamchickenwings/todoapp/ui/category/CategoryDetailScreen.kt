package com.scamchickenwings.todoapp.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.MoreMenu
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.TodoItemRow
import com.scamchickenwings.todoapp.ui.todo.list.TodoListEvent
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.sectionTitle
import com.scamchickenwings.todoapp.ui.todo.sectionTrailing
import com.scamchickenwings.todoapp.ui.todo.todoDoneMessage

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

class CategoryDetailActions(
    val back: () -> Unit,
    val addTodo: () -> Unit,
    val openTodo: (Long) -> Unit,
    val toggleDone: (TodoListItem) -> Unit,
    val edit: () -> Unit,
    val delete: () -> Unit,
    val retry: () -> Unit,
)

@Composable
fun CategoryDetailRoute(
    onBack: () -> Unit,
    onAddTodo: (Long) -> Unit,
    onOpenTodo: (Long) -> Unit,
    viewModel: CategoryDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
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
    LaunchedEffect(state is CategoryDetailState.Gone) {
        if (state is CategoryDetailState.Gone) onBack()
    }
    CategoryDetailScreen(
        state = state,
        snackbar = snackbar,
        actions = CategoryDetailActions(
            back = onBack,
            addTodo = { onAddTodo(viewModel.categoryId) },
            openTodo = onOpenTodo,
            toggleDone = viewModel::toggleDone,
            edit = { editing = true },
            delete = viewModel::delete,
            retry = viewModel::retry,
        ),
    )
    val category = (state as? CategoryDetailState.Loaded)?.category
    if (editing && category != null) {
        CategoryEditSheet(category, onSaved = { editing = false }, onDismiss = { editing = false })
    }
}

/** S15, one category: its name and progress, then its todos grouped as on S04, with every done one last. */
@Composable
fun CategoryDetailScreen(state: CategoryDetailState, snackbar: SnackbarHostState, actions: CategoryDetailActions) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val loaded = state as? CategoryDetailState.Loaded
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(onBack = actions.back) {
                if (loaded != null) MoreMenu(onEdit = actions.edit, onDelete = { confirmDelete = true })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (loaded != null) {
                AddButton(
                    label = stringResource(R.string.todo_add),
                    description = stringResource(R.string.todo_add_description),
                    onClick = actions.addTodo,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = ListEndPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            when (state) {
                CategoryDetailState.Loading, CategoryDetailState.Gone -> Unit
                CategoryDetailState.Failed -> item(key = "failed") { LoadFailedBanner(actions.retry) }
                is CategoryDetailState.Loaded -> {
                    item(key = "name") { CategoryHeading(state.category) }
                    if (state.sections.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.category_empty_title),
                                body = stringResource(R.string.category_empty_body),
                            )
                        }
                    }
                    state.sections.forEach { section ->
                        item(key = "header-${section.key}") {
                            SectionHeader(
                                title = sectionTitle(section.key, state.today),
                                trailing = sectionTrailing(section, state.today),
                                modifier = Modifier
                                    .animateItem()
                                    .padding(top = Spacing.betweenSections - Spacing.betweenCards),
                            )
                        }
                        items(section.items, key = { it.todo.id }) { item ->
                            TodoItemRow(
                                item = item,
                                today = state.today,
                                onOpen = { actions.openTodo(item.todo.id) },
                                onToggle = { actions.toggleDone(item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete && loaded != null) {
        DangerDialog(
            title = stringResource(R.string.category_delete_title),
            body = stringResource(R.string.category_delete_body, loaded.category.name),
            confirm = stringResource(R.string.category_delete_confirm),
            onConfirm = {
                confirmDelete = false
                actions.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun CategoryHeading(category: Category) {
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.x8),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(category.icon)
        Column(Modifier.weight(1f)) {
            Text(
                category.name,
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.headingScreen,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                categoryProgress(category),
                style = TodoTheme.type.bodyDefault,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
