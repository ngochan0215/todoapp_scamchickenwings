package com.scamchickenwings.todoapp.ui.dashboard

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.stats.StreakHighlight
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.AllDoneArt
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.FallingPetals
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.HabitStickerTile
import com.scamchickenwings.todoapp.ui.components.HabitStickerTilePlaceholder
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TodayHeader
import com.scamchickenwings.todoapp.ui.components.TodoRowPlaceholder
import com.scamchickenwings.todoapp.ui.components.rememberPetalFall
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.CheckInSheet
import com.scamchickenwings.todoapp.ui.habit.checkInMessage
import com.scamchickenwings.todoapp.ui.habit.formatDate
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.TodoItemRow
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.todoDoneMessage
import java.time.LocalDate

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

/** Tiles lean a little either way, like stickers pressed on by hand (Figma: +4° and −3°). */
private val TileTilts = listOf(4f, -3f)

/** [topInset] is the status bar height: the blue header draws behind it. */
@Composable
fun DashboardRoute(
    topInset: Dp,
    onAddTodo: () -> Unit,
    onOpenTodo: (Long) -> Unit,
    onOpenHabit: (Long) -> Unit,
    onOpenBreak: () -> Unit,
    onOpenFocus: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val dayPart by viewModel.dayPart.collectAsStateWithLifecycle()
    val tearOff by viewModel.tearOff.collectAsStateWithLifecycle()
    val habitBreak by viewModel.habitBreak.collectAsStateWithLifecycle()
    val focus by viewModel.focus.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LightStatusBarIcons()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val duration = context.snackbarDuration()
            when (event) {
                is DashboardEvent.CheckedIn -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.habit_checked_in, event.name),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoCheckIn(event.habitId)
                }
                is DashboardEvent.Skipped -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.habit_skipped, event.name),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoCheckIn(event.habitId)
                }
                DashboardEvent.Undone ->
                    snackbar.showSnackbar(resources.getString(R.string.habit_check_in_undone), duration = duration)
                is DashboardEvent.Failed ->
                    snackbar.showSnackbar(resources.getString(event.error.checkInMessage), duration = duration)
                is DashboardEvent.TodoDone -> {
                    val result = snackbar.showSnackbar(
                        message = resources.todoDoneMessage(event.title, event.next),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoTodo(event.todoId)
                }
                DashboardEvent.TodoReopened ->
                    snackbar.showSnackbar(resources.getString(R.string.todo_marked_not_done), duration = duration)
                DashboardEvent.TodoFailed ->
                    snackbar.showSnackbar(resources.getString(R.string.error_generic), duration = duration)
                is DashboardEvent.TornOff -> {
                    val count = event.moved.size
                    val result = snackbar.showSnackbar(
                        message = if (count > 0) {
                            resources.getQuantityString(R.plurals.tear_off_moved, count, count)
                        } else {
                            resources.getString(R.string.tear_off_done)
                        },
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoTearOff(event)
                }
            }
        }
    }

    DashboardScreen(
        today = today,
        dayPart = dayPart,
        tearOff = tearOff,
        state = state,
        habitBreak = habitBreak,
        focus = focus,
        topInset = topInset,
        snackbar = snackbar,
        actions = DashboardActions(
            onToggleHabit = viewModel::toggle,
            onCheckInWithNote = viewModel::checkIn,
            onSkipHabit = viewModel::skip,
            onToggleTodo = viewModel::toggleTodo,
            onOpenTodo = onOpenTodo,
            onOpenHabit = onOpenHabit,
            onOpenBreak = onOpenBreak,
            onOpenFocus = onOpenFocus,
            onAddTodo = onAddTodo,
            onRetry = viewModel::retry,
            onTearOff = viewModel::tearOff,
        ),
    )
}

class DashboardActions(
    val onToggleHabit: (TodayHabit) -> Unit,
    /** P04 (A13, A14): from a long press on a tile. */
    val onCheckInWithNote: (TodayHabit, String) -> Unit,
    val onSkipHabit: (TodayHabit, String) -> Unit,
    val onToggleTodo: (TodoListItem) -> Unit,
    val onOpenTodo: (Long) -> Unit,
    /** C07: from the streak line. */
    val onOpenHabit: (Long) -> Unit,
    /** G03 */
    val onOpenBreak: () -> Unit,
    /** G04 */
    val onOpenFocus: () -> Unit,
    val onAddTodo: () -> Unit,
    val onRetry: () -> Unit,
    /** G01: from "Wrap up today", with the todos to move to tomorrow. */
    val onTearOff: (List<Long>) -> Unit,
)

@Composable
fun DashboardScreen(
    today: LocalDate,
    dayPart: DayPart,
    tearOff: TearOff,
    state: DashboardState,
    habitBreak: HabitBreak?,
    focus: FocusSession?,
    topInset: Dp,
    snackbar: SnackbarHostState,
    actions: DashboardActions,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold pads for the bottom bar; the header pads for the status bar itself.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            // Figma's default frame shows the add button as an icon; the shared button keeps its label, as on S04.
            if (state !is DashboardState.Failed) {
                AddButton(
                    label = stringResource(R.string.todo_add),
                    description = stringResource(R.string.todo_add_description),
                    onClick = actions.onAddTodo,
                )
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        val allDone = (state as? DashboardState.Loaded)?.allDone == true
        // G12, G13: on "All done" the fireworks or the lotus take the petals' place.
        val petals = rememberPetalFall(enabled = !allDone)
        var screenHeight by remember { mutableIntStateOf(0) }
        // Something was still open today, so finishing it is worth a celebration; opening a finished day is not.
        var hadOpen by rememberSaveable(today) { mutableStateOf(false) }
        if (state is DashboardState.Loaded && !state.isEmpty && !allDone) SideEffect { hadOpen = true }
        petals?.let { FallingPetals(it, { screenHeight }, Modifier.fillMaxSize().padding(padding)) }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .onSizeChanged { screenHeight = it.height }
                .verticalScroll(scroll)
                .padding(bottom = ListEndPadding),
        ) {
            val (headline, status) = headerText(state)
            // G01: the sheet opens from the peeled sticker, and closes by itself once torn off.
            var wrapUpOpen by rememberSaveable { mutableStateOf(false) }
            val ready = tearOff == TearOff.READY && state is DashboardState.Loaded
            if (wrapUpOpen && ready) {
                WrapUpSheet(
                    today = today,
                    state = state,
                    onTearOff = { ids -> wrapUpOpen = false; actions.onTearOff(ids) },
                    onDismiss = { wrapUpOpen = false },
                )
            }
            TodayHeader(
                today = today,
                greeting = stringResource(dayPart.greeting),
                headline = headline,
                status = if (tearOff == TearOff.WRAPPED && state is DashboardState.Loaded) {
                    stringResource(R.string.tear_off_wrapped_status)
                } else {
                    status
                },
                week = (state as? DashboardState.Loaded)?.week,
                topInset = topInset,
                onTearOff = if (ready) ({ wrapUpOpen = true }) else null,
                behind = {
                    petals?.let { FallingPetals(it, { screenHeight }, Modifier.matchParentSize(), scrolled = { scroll.value }) }
                },
            )
            Column(
                Modifier.padding(top = Spacing.x16),
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenSections),
            ) {
                when (state) {
                    DashboardState.Loading -> {
                        HabitsSection(trailing = null, rememberLazyListState()) {
                            items(3) { HabitStickerTilePlaceholder() }
                        }
                        TodosSection(trailing = null) {
                            repeat(3) { TodoRowPlaceholder() }
                        }
                    }
                    DashboardState.Failed -> LoadFailedBanner(actions.onRetry, Modifier.padding(horizontal = Spacing.screenMargin))
                    is DashboardState.Loaded -> {
                        TodayNotes(habitBreak, focus, actions)
                        LoadedBody(today, state, actions, celebrate = hadOpen, onCelebrated = { hadOpen = false })
                    }
                }
            }
        }
    }
}

/** What is going on besides today's list: the focus timer (G04) and a break from habits (G03). */
@Composable
private fun TodayNotes(habitBreak: HabitBreak?, focus: FocusSession?, actions: DashboardActions) {
    if (habitBreak == null && focus == null) return
    Column(
        Modifier.padding(horizontal = Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        focus?.let {
            val name = it.target.name
            val end = it.endsAt?.let { at -> formatTime(at) }
            Banner(
                text = when {
                    end != null && it.phase == FocusPhase.BREAK -> stringResource(R.string.focus_today_break, end)
                    end != null -> stringResource(R.string.focus_today_running, name, end)
                    it.isPaused -> stringResource(R.string.focus_today_paused, name)
                    it.phase == FocusPhase.BREAK_OVER -> stringResource(R.string.focus_break_over_title)
                    else -> stringResource(R.string.focus_today_over, name)
                },
                tone = BannerTone.Info,
                action = stringResource(R.string.focus_open),
                onAction = actions.onOpenFocus,
            )
        }
        habitBreak?.let {
            Banner(
                text = stringResource(R.string.break_on_until, formatDate(it.end)),
                tone = BannerTone.Info,
                action = stringResource(R.string.break_change),
                onAction = actions.onOpenBreak,
            )
        }
    }
}

@Composable
private fun LoadedBody(
    today: LocalDate,
    state: DashboardState.Loaded,
    actions: DashboardActions,
    celebrate: Boolean,
    onCelebrated: () -> Unit,
) {
    if (state.isEmpty) {
        EmptyState(
            title = stringResource(R.string.today_empty_title),
            body = stringResource(R.string.today_empty_body),
            modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        )
        return
    }
    if (state.allDone) {
        val title = stringResource(R.string.today_done_title)
        val modifier = Modifier.padding(horizontal = Spacing.screenMargin)
        val style = TodoTheme.style
        if (style == AppStyle.BASIC) {
            EmptyState(title, doneBody(state), modifier)
        } else {
            EmptyState(title, doneBody(state), modifier) { AllDoneArt(style, celebrate, onCelebrated) }
        }
    }
    if (state.habits.isNotEmpty()) HabitsRow(today, state, actions)
    state.streak?.let { streak ->
        StreakLine(
            streak = streak,
            onOpen = { actions.onOpenHabit(streak.habit.id) },
            modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        )
    }
    if (state.todos.isNotEmpty()) {
        TodosSection(todosTrailing(state)) {
            state.todos.forEach { item ->
                key(item.todo.id) {
                    TodoItemRow(
                        item = item,
                        today = today,
                        onOpen = { actions.onOpenTodo(item.todo.id) },
                        onToggle = { actions.onToggleTodo(item) },
                    )
                }
            }
        }
    }
}

/** C07: "9-day streak" with the habit under it; amber is the design's colour for streak flames. */
@Composable
private fun StreakLine(streak: StreakHighlight, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.page
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Box(
            Modifier.size(40.dp).background(TodoTheme.colors.attentionContainer, TodoTheme.shapes.dayCell),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_flame),
                contentDescription = null,
                tint = TodoTheme.colors.attentionFg,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                pluralStringResource(R.plurals.habit_streak_days, streak.days, streak.days),
                style = TodoTheme.type.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (streak.openToday) stringResource(R.string.today_streak_open, streak.habit.name) else streak.habit.name,
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun HabitsRow(today: LocalDate, state: DashboardState.Loaded, actions: DashboardActions) {
    // P04 opens for one habit; it closes by itself if that habit leaves the row.
    var sheetFor by rememberSaveable { mutableStateOf<Long?>(null) }
    val sheetItem = state.habits.firstOrNull { it.habit.id == sheetFor && it.state != TileState.Done }
    if (sheetItem != null) {
        CheckInSheet(
            name = sheetItem.habit.name,
            subtitle = stringResource(R.string.check_in_today_subtitle, formatDueDate(today, today)),
            onCheckIn = { note -> sheetFor = null; actions.onCheckInWithNote(sheetItem, note) },
            onSkip = { note -> sheetFor = null; actions.onSkipHabit(sheetItem, note) },
            onDismiss = { sheetFor = null },
        )
    }
    val trailing = when {
        state.progress.left > 0 -> pluralStringResource(R.plurals.today_left, state.progress.left, state.progress.left)
        state.progress.done > 0 -> stringResource(R.string.today_all_done)
        // All skipped, or on a break (G03): nothing was done.
        else -> null
    }
    // A new day starts the row from its first tile. A habit that lands in front of the first tile
    // (a new day, a new habit) would otherwise sit off-screen, because the row keeps its tile in place.
    key(today) {
        val row = rememberLazyListState()
        val firstId = state.habits.first().habit.id
        LaunchedEffect(firstId) {
            if (row.firstVisibleItemIndex <= 1) row.scrollToItem(0)
        }
        HabitsSection(trailing, row) {
            items(state.habits, key = { it.habit.id }) { item ->
                HabitTile(
                    item,
                    onToggle = { actions.onToggleHabit(item) },
                    // Done tiles have nothing left to note or skip: tap takes them back.
                    onLongPress = if (item.state != TileState.Done) ({ sheetFor = item.habit.id }) else null,
                )
            }
        }
    }
}

/** The "Todos" header and today's rows (C03): overdue first, then due today, then done today. */
@Composable
private fun TodosSection(trailing: String?, rows: @Composable () -> Unit) {
    Column(
        Modifier.padding(horizontal = Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
    ) {
        SectionHeader(title = stringResource(R.string.nav_todos), trailing = trailing)
        rows()
    }
}

/** "1 overdue · 4 left", "4 left" or "All done" (Figma S02). */
@Composable
private fun todosTrailing(state: DashboardState.Loaded): String {
    val left = state.todoProgress.left
    if (left == 0) return stringResource(R.string.today_all_done)
    val leftText = pluralStringResource(R.plurals.today_left, left, left)
    if (state.overdue == 0) return leftText
    return stringResource(
        R.string.today_overdue_and_left,
        pluralStringResource(R.plurals.today_overdue, state.overdue, state.overdue),
        leftText,
    )
}

/** "4 habits stamped and 5 todos finished. …" (C05). */
@Composable
private fun doneBody(state: DashboardState.Loaded): String {
    val habits = state.progress.done
    val todos = state.todoProgress.done
    val habitsText = pluralStringResource(R.plurals.today_n_habits, habits, habits)
    val todosText = pluralStringResource(R.plurals.today_n_todos, todos, todos)
    return when {
        habits > 0 && todos > 0 -> stringResource(R.string.today_done_body_both, habitsText, todosText)
        todos > 0 -> stringResource(R.string.today_done_body_todos, todosText)
        else -> stringResource(R.string.today_done_body_habits, habitsText)
    }
}

/** The "Habits" header and the sideways row, which runs to the screen edges. */
@Composable
private fun HabitsSection(trailing: String?, row: LazyListState, tiles: LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
        SectionHeader(
            title = stringResource(R.string.nav_habits),
            trailing = trailing,
            modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        )
        LazyRow(
            state = row,
            // Room around the row for the tilt and the sticker shadow (Figma: 6 above, 10 below).
            contentPadding = PaddingValues(start = Spacing.screenMargin + 2.dp, end = Spacing.screenMargin, top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
            content = tiles,
        )
    }
}

@Composable
private fun HabitTile(item: TodayHabit, onToggle: () -> Unit, onLongPress: (() -> Unit)?) {
    val name = item.habit.name
    val target = item.habit.targetCount
    val detail = when (item.state) {
        TileState.Done -> stringResource(R.string.tile_done_at, item.doneAt?.let { formatTime(it) }.orEmpty())
        TileState.Partial -> stringResource(R.string.tile_count, item.count, target)
        TileState.Due -> stringResource(R.string.tile_tap_to_stick)
        TileState.Skipped -> stringResource(R.string.tile_skipped)
    }
    val label = when (item.state) {
        TileState.Done -> stringResource(R.string.stamp_done, name)
        TileState.Partial -> stringResource(R.string.stamp_partial, name, item.count, target)
        TileState.Due -> stringResource(R.string.stamp_due, name)
        TileState.Skipped -> stringResource(R.string.stamp_skipped, name)
    }
    HabitStickerTile(
        name = name,
        icon = HabitIcon.fromKey(item.habit.icon),
        color = StickerColor.fromHex(item.habit.color),
        state = item.state,
        detail = detail,
        label = label,
        tilt = TileTilts[(item.habit.id % TileTilts.size).toInt()],
        onToggle = onToggle,
        onLongPress = onLongPress,
        longPressLabel = stringResource(R.string.check_in_open_sheet),
    )
}

/** The headline and status line for each state (Figma S02 frames). */
@Composable
private fun headerText(state: DashboardState): Pair<String, String> = when (state) {
    DashboardState.Loading ->
        stringResource(R.string.nav_today) to stringResource(R.string.today_loading_status)
    DashboardState.Failed ->
        stringResource(R.string.nav_today) to stringResource(R.string.today_failed_status)
    is DashboardState.Loaded -> {
        val habits = state.progress
        val todos = state.todoProgress
        val headline = when {
            state.isEmpty -> stringResource(R.string.today_fresh_title)
            state.allDone && habits.done > 0 ->
                pluralStringResource(R.plurals.today_all_stickers_in, habits.done, habits.done)
            state.allDone -> stringResource(R.string.today_done_title)
            // No habits today: a sticker count would always say 0.
            state.habits.isEmpty() -> stringResource(R.string.nav_today)
            else -> pluralStringResource(R.plurals.today_stickers_so_far, habits.done, habits.done)
        }
        val status = when {
            state.isEmpty -> stringResource(R.string.today_fresh_status)
            state.allDone -> when {
                state.habits.isEmpty() -> stringResource(R.string.today_all_done_status_todos)
                state.todos.isEmpty() -> stringResource(R.string.today_all_done_status)
                else -> stringResource(R.string.today_all_done_status_both)
            }
            habits.left > 0 && todos.left > 0 -> stringResource(
                R.string.today_both_left,
                pluralStringResource(R.plurals.today_n_habits, habits.left, habits.left),
                pluralStringResource(R.plurals.today_n_todos, todos.left, todos.left),
            )
            habits.left > 0 -> pluralStringResource(R.plurals.today_habits_left, habits.left, habits.left)
            todos.left > 0 -> pluralStringResource(R.plurals.today_todos_left, todos.left, todos.left)
            // Only skipped habits: nothing left and nothing done.
            else -> stringResource(R.string.today_fresh_status)
        }
        headline to status
    }
}

/** White status bar icons over the blue header; the previous setting comes back on leaving. */
@Composable
private fun LightStatusBarIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val before = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = before }
    }
}
