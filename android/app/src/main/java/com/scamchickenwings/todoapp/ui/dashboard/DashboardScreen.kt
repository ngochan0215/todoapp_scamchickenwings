package com.scamchickenwings.todoapp.ui.dashboard

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.HabitStickerTile
import com.scamchickenwings.todoapp.ui.components.HabitStickerTilePlaceholder
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TodayHeader
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.checkInMessage
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import java.time.LocalDate

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

/** Tiles lean a little either way, like stickers pressed on by hand (Figma: +4° and −3°). */
private val TileTilts = listOf(4f, -3f)

/** [topInset] is the status bar height: the blue header draws behind it. */
@Composable
fun DashboardRoute(topInset: Dp, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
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
                DashboardEvent.Undone ->
                    snackbar.showSnackbar(resources.getString(R.string.habit_check_in_undone), duration = duration)
                is DashboardEvent.Failed ->
                    snackbar.showSnackbar(resources.getString(event.error.checkInMessage), duration = duration)
            }
        }
    }

    DashboardScreen(
        today = today,
        state = state,
        topInset = topInset,
        snackbar = snackbar,
        onToggle = viewModel::toggle,
        onRetry = viewModel::retry,
    )
}

@Composable
fun DashboardScreen(
    today: LocalDate,
    state: DashboardState,
    topInset: Dp,
    snackbar: SnackbarHostState,
    onToggle: (TodayHabit) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold pads for the bottom bar; the header pads for the status bar itself.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = ListEndPadding),
        ) {
            val (headline, status) = headerText(state)
            TodayHeader(
                today = today,
                headline = headline,
                status = status,
                week = (state as? DashboardState.Loaded)?.week,
                topInset = topInset,
            )
            Column(
                Modifier.padding(top = Spacing.x16),
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenSections),
            ) {
                when (state) {
                    DashboardState.Loading -> HabitsSection(trailing = null, rememberLazyListState()) {
                        items(3) { HabitStickerTilePlaceholder() }
                    }
                    DashboardState.Failed -> Banner(
                        text = stringResource(R.string.today_load_failed),
                        tone = BannerTone.Warning,
                        action = stringResource(R.string.action_try_again),
                        onAction = onRetry,
                        modifier = Modifier.padding(horizontal = Spacing.screenMargin),
                    )
                    is DashboardState.Loaded -> LoadedBody(today, state, onToggle)
                }
            }
        }
    }
}

@Composable
private fun LoadedBody(today: LocalDate, state: DashboardState.Loaded, onToggle: (TodayHabit) -> Unit) {
    val progress = state.progress
    if (state.habits.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.today_empty_title),
            body = stringResource(R.string.today_empty_body),
            modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        )
        return
    }
    if (progress.allDone) {
        EmptyState(
            title = stringResource(R.string.today_done_title),
            body = pluralStringResource(R.plurals.today_done_body, progress.done, progress.done),
            modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        )
    }
    val trailing = if (progress.left == 0) {
        stringResource(R.string.today_all_done)
    } else {
        pluralStringResource(R.plurals.today_left, progress.left, progress.left)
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
                HabitTile(item, onToggle = { onToggle(item) })
            }
        }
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
private fun HabitTile(item: TodayHabit, onToggle: () -> Unit) {
    val name = item.habit.name
    val detail = when (item.state) {
        TileState.Done -> stringResource(R.string.tile_done_at, item.doneAt?.let { formatTime(it) }.orEmpty())
        TileState.Due -> stringResource(R.string.tile_tap_to_stick)
        TileState.Skipped -> stringResource(R.string.tile_skipped)
    }
    val label = when (item.state) {
        TileState.Done -> stringResource(R.string.stamp_done, name)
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
        val p = state.progress
        when {
            p.allDone -> pluralStringResource(R.plurals.today_all_stickers_in, p.done, p.done) to
                stringResource(R.string.today_all_done_status)
            p.left == 0 -> stringResource(R.string.today_fresh_title) to stringResource(R.string.today_fresh_status)
            else -> pluralStringResource(R.plurals.today_stickers_so_far, p.done, p.done) to
                pluralStringResource(R.plurals.today_habits_left, p.left, p.left)
        }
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
