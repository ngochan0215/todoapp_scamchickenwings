package com.scamchickenwings.todoapp.ui.habit.list

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitCard
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.habit.scheduleText
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

@Composable
fun HabitListRoute(
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    viewModel: HabitListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            // 4 s, or 10 s while TalkBack is on so there is time to reach Undo.
            val talkBack = context.getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
            val duration = if (talkBack) SnackbarDuration.Long else SnackbarDuration.Short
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
                    snackbar.showSnackbar(resources.getString(event.error.message), duration = duration)
            }
        }
    }

    HabitListScreen(
        state = state,
        snackbar = snackbar,
        onAddHabit = onAddHabit,
        onOpenHabit = onOpenHabit,
        onToggleStamp = viewModel::toggleStamp,
    )
}

@Composable
fun HabitListScreen(
    state: HabitListState,
    snackbar: SnackbarHostState,
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onToggleStamp: (HabitListItem) -> Unit,
) {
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
                    subtitle = items?.takeIf { it.isNotEmpty() }
                        ?.let { pluralStringResource(R.plurals.habits_active, it.size, it.size) },
                )
            }
            when (state) {
                // Room answers within a frame; a blank list avoids a spinner flash.
                HabitListState.Loading -> Unit
                HabitListState.Failed -> item(key = "failed") {
                    EmptyState(
                        title = stringResource(R.string.nav_habits),
                        body = stringResource(R.string.error_generic),
                    )
                }
                is HabitListState.Loaded ->
                    if (state.items.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.habits_empty_title),
                                body = stringResource(R.string.habits_empty_body),
                            )
                        }
                    } else {
                        items(state.items, key = { it.habit.id }) { item ->
                            HabitCard(
                                name = item.habit.name,
                                icon = HabitIcon.fromKey(item.habit.icon),
                                color = StickerColor.fromHex(item.habit.color),
                                schedule = scheduleText(item.habit, state.today),
                                stamp = item.stamp,
                                week = item.week,
                                onClick = { onOpenHabit(item.habit.id) },
                                onToggleStamp = { onToggleStamp(item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
            }
        }
    }
}

private val HabitError?.message: Int
    get() = when (this) {
        HabitError.NOT_TODAY -> R.string.habit_error_not_today
        HabitError.NOT_SCHEDULED, HabitError.NOT_STARTED -> R.string.habit_error_not_scheduled
        HabitError.NOT_FOUND -> R.string.habit_error_not_found
        else -> R.string.error_generic
    }
