package com.scamchickenwings.todoapp.ui.habit.list

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitCard
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.PlannerButton
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.checkInMessage
import com.scamchickenwings.todoapp.ui.habit.scheduleText
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

@Composable
fun HabitListRoute(
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onOpenArchived: () -> Unit,
    onOpenPlanner: (() -> Unit)?,
    viewModel: HabitListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val duration = context.snackbarDuration()
            when (event) {
                is HabitListEvent.CheckedIn -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.habit_checked_in, event.name),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoCheckIn(event.habitId)
                }
                HabitListEvent.Undone ->
                    snackbar.showSnackbar(resources.getString(R.string.habit_check_in_undone), duration = duration)
                is HabitListEvent.Failed ->
                    snackbar.showSnackbar(resources.getString(event.error.checkInMessage), duration = duration)
            }
        }
    }

    HabitListScreen(
        state = state,
        snackbar = snackbar,
        onAddHabit = onAddHabit,
        onOpenHabit = onOpenHabit,
        onToggleStamp = viewModel::toggleStamp,
        onOpenArchived = onOpenArchived,
        onOpenPlanner = onOpenPlanner,
        onRetry = viewModel::retry,
        onReorder = viewModel::reorder,
    )
}

@Composable
fun HabitListScreen(
    state: HabitListState,
    snackbar: SnackbarHostState,
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onToggleStamp: (HabitListItem) -> Unit,
    onOpenArchived: () -> Unit,
    /** H01; null when the app was built without a planner server. */
    onOpenPlanner: (() -> Unit)?,
    onRetry: () -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val listState = rememberLazyListState()
    val loadedItems = (state as? HabitListState.Loaded)?.items.orEmpty()
    val drag = remember { HabitDrag(listState) }
    // The database's order, until a drag or a move changes it here.
    LaunchedEffect(loadedItems) { if (drag.draggingId == null) drag.order = null }
    val shown = drag.order ?: loadedItems
    // Read when a drag starts: the gesture outlives the composition that set it up.
    val latestShown by rememberUpdatedState(shown)
    val move = { from: Int, to: Int ->
        val ids = shown.map { it.habit.id }.toMutableList()
        ids.add(to, ids.removeAt(from))
        drag.order = ids.map { id -> shown.first { it.habit.id == id } }
        onReorder(ids)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars and the bottom bar.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            AddButton(
                label = stringResource(R.string.habit_add),
                description = stringResource(R.string.habit_add_description),
                onClick = onAddHabit,
            )
        },
    ) { padding ->
        val items = (state as? HabitListState.Loaded)?.items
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
                RootTopBar(
                    title = stringResource(R.string.nav_habits),
                    subtitle = items?.takeIf { it.isNotEmpty() }?.let {
                        val count = pluralStringResource(R.plurals.habits_active, it.size, it.size)
                        if (it.size > 1) stringResource(R.string.habits_reorder_hint, count) else count
                    },
                ) {
                    onOpenPlanner?.let { PlannerButton(it) }
                    IconButton(onClick = onOpenArchived) {
                        Icon(
                            painterResource(R.drawable.ic_archive),
                            contentDescription = stringResource(R.string.archived_title),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            when (state) {
                // Room answers within a frame; a blank list avoids a spinner flash.
                HabitListState.Loading -> Unit
                HabitListState.Failed -> item(key = "failed") { LoadFailedBanner(onRetry) }
                is HabitListState.Loaded ->
                    if (state.items.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.habits_empty_title),
                                body = stringResource(R.string.habits_empty_body),
                            )
                        }
                    } else {
                        itemsIndexed(shown, key = { _, item -> item.habit.id }) { index, item ->
                            val id = item.habit.id
                            val dragged = drag.draggingId == id
                            val moveUp = stringResource(R.string.habit_move_up)
                            val moveDown = stringResource(R.string.habit_move_down)
                            HabitCard(
                                name = item.habit.name,
                                icon = HabitIcon.fromKey(item.habit.icon),
                                color = StickerColor.fromHex(item.habit.color),
                                schedule = scheduleText(item.habit, state.today),
                                stamp = item.stamp,
                                week = item.week,
                                onClick = { onOpenHabit(id) },
                                onToggleStamp = { onToggleStamp(item) },
                                doneCount = item.count,
                                target = item.habit.targetCount,
                                modifier = Modifier
                                    .then(
                                        if (dragged) {
                                            Modifier.zIndex(1f).graphicsLayer { translationY = drag.offset }
                                        } else {
                                            Modifier.animateItem()
                                        },
                                    )
                                    .pointerInput(id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { drag.start(id, latestShown) },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                drag.dragBy(amount.y)
                                            },
                                            onDragEnd = { drag.end()?.let(onReorder) },
                                            onDragCancel = { drag.end()?.let(onReorder) },
                                        )
                                    }
                                    // A15 without dragging: TalkBack's actions menu.
                                    .semantics {
                                        customActions = buildList {
                                            if (index > 0) add(CustomAccessibilityAction(moveUp) { move(index, index - 1); true })
                                            if (index < shown.lastIndex) {
                                                add(CustomAccessibilityAction(moveDown) { move(index, index + 1); true })
                                            }
                                        }
                                    },
                            )
                        }
                    }
            }
        }
    }
}

/**
 * A15: one card dragged after a long press. While it moves, [order] is the list on screen; the card
 * swaps with the one under its centre and stays under the finger.
 */
@Stable
private class HabitDrag(private val listState: LazyListState) {
    var draggingId by mutableStateOf<Long?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    var order by mutableStateOf<List<HabitListItem>?>(null)

    fun start(id: Long, items: List<HabitListItem>) {
        draggingId = id
        offset = 0f
        order = items
    }

    fun dragBy(dy: Float) {
        val id = draggingId ?: return
        val list = order ?: return
        offset += dy
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == id } ?: return
        val centre = current.offset + offset + current.size / 2f
        val target = visible.firstOrNull {
            it.key is Long && it.key != id && centre >= it.offset && centre < it.offset + it.size
        } ?: return
        val from = list.indexOfFirst { it.habit.id == id }
        val to = list.indexOfFirst { it.habit.id == target.key }
        if (from < 0 || to < 0) return
        order = list.toMutableList().apply { add(to, removeAt(from)) }
        // The card is now laid out in the target's slot: move the offset by as much, so it stays put.
        val newTop = if (to > from) target.offset + target.size - current.size else target.offset
        offset -= newTop - current.offset
    }

    /** The new order's ids, or null when nothing was dragged. */
    fun end(): List<Long>? {
        val ids = order?.map { it.habit.id }.takeIf { draggingId != null }
        draggingId = null
        offset = 0f
        return ids
    }
}
