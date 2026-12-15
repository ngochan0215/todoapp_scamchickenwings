package com.scamchickenwings.todoapp.ui.habit.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.DayCell
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.WeekMarkState
import com.scamchickenwings.todoapp.ui.habit.checkInMessage
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.habit.scheduleText
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HabitDetailRoute(onBack: () -> Unit, onEdit: (Long) -> Unit, viewModel: HabitDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.errors.collect { error ->
            snackbar.showSnackbar(resources.getString(error.checkInMessage), duration = context.snackbarDuration())
        }
    }
    // Deleted here, or gone while the screen was open: nothing left to show.
    LaunchedEffect(state is HabitDetailState.Gone) {
        if (state is HabitDetailState.Gone) onBack()
    }

    HabitDetailScreen(
        state = state,
        snackbar = snackbar,
        actions = HabitDetailActions(
            back = onBack,
            edit = { (state as? HabitDetailState.Loaded)?.let { onEdit(it.habit.id) } },
            delete = viewModel::delete,
            checkIn = viewModel::checkIn,
            undoCheckIn = viewModel::undoCheckIn,
            previousMonth = viewModel::previousMonth,
            nextMonth = viewModel::nextMonth,
        ),
    )
}

class HabitDetailActions(
    val back: () -> Unit,
    val edit: () -> Unit,
    val delete: () -> Unit,
    val checkIn: () -> Unit,
    val undoCheckIn: () -> Unit,
    val previousMonth: () -> Unit,
    val nextMonth: () -> Unit,
)

@Composable
fun HabitDetailScreen(state: HabitDetailState, snackbar: SnackbarHostState, actions: HabitDetailActions) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val loaded = state as? HabitDetailState.Loaded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(onBack = actions.back) {
                if (loaded != null) MoreMenu(onEdit = actions.edit, onDelete = { confirmDelete = true })
            }
        },
        bottomBar = {
            when (loaded?.stamp) {
                StampState.Due -> ActionBar {
                    PrimaryButton(stringResource(R.string.habit_check_in_today), onClick = actions.checkIn)
                }
                StampState.Done -> ActionBar {
                    SecondaryButton(stringResource(R.string.habit_undo_today), onClick = actions.undoCheckIn)
                }
                // Not a habit day (or skipped, A13): nothing to do today.
                else -> Unit
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitDetailState.Loading, HabitDetailState.Gone -> Unit
                HabitDetailState.Failed -> EmptyState(
                    title = stringResource(R.string.nav_habits),
                    body = stringResource(R.string.error_generic),
                    modifier = Modifier.padding(horizontal = Spacing.screenMargin),
                )
                is HabitDetailState.Loaded -> DetailBody(state, actions)
            }
        }
    }

    if (confirmDelete && loaded != null) {
        DangerDialog(
            title = stringResource(R.string.habit_delete_title),
            body = stringResource(R.string.habit_delete_body, loaded.habit.name),
            confirm = stringResource(R.string.habit_delete_confirm),
            onConfirm = {
                confirmDelete = false
                actions.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun MoreMenu(onEdit: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painterResource(R.drawable.ic_ellipsis_vertical),
                contentDescription = stringResource(R.string.action_more),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = TodoTheme.shapes.page,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            MenuItem(R.drawable.ic_pencil, stringResource(R.string.action_edit), MaterialTheme.colorScheme.onSurface) {
                open = false
                onEdit()
            }
            MenuItem(R.drawable.ic_trash_2, stringResource(R.string.action_delete), MaterialTheme.colorScheme.error) {
                open = false
                onDelete()
            }
        }
    }
}

@Composable
private fun MenuItem(icon: Int, text: String, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = TodoTheme.type.bodyLarge, color = color) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = color) },
        onClick = onClick,
        modifier = Modifier.width(220.dp),
    )
}

@Composable
private fun DetailBody(state: HabitDetailState.Loaded, actions: HabitDetailActions) {
    val habit = state.habit
    val color = StickerColor.fromHex(habit.color)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(bottom = Spacing.x24),
        verticalArrangement = Arrangement.spacedBy(Spacing.x16),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(HabitIcon.fromKey(habit.icon), color, Modifier.size(56.dp))
            Spacer(Modifier.width(Spacing.x16))
            Column(Modifier.weight(1f)) {
                Text(
                    habit.name,
                    modifier = Modifier.semantics { heading() },
                    style = TodoTheme.type.headingScreen,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                habit.description?.let {
                    Text(it, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_repeat),
                contentDescription = null,
                tint = TodoTheme.colors.scheduleFg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(Spacing.x8))
            Text(scheduleText(habit, state.today), style = TodoTheme.type.labelDefault, color = TodoTheme.colors.scheduleFg)
        }

        state.checkedInAt?.let { at ->
            Banner(stringResource(R.string.habit_checked_in_at, formatTime(at)), BannerTone.Info)
        }

        StatsCard(state)

        MonthCard(state, color.color, actions)
    }
}

/** The card shape shared by the stats and the calendar. */
@Composable
private fun Modifier.detailCard(): Modifier {
    val shape = TodoTheme.shapes.page
    return fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}

/** Current streak, best streak and this month's rate (Figma S07 "Stats"). */
@Composable
private fun StatsCard(state: HabitDetailState.Loaded) {
    Row(Modifier.detailCard().padding(1.dp)) {
        Stat(state.currentStreak.toString(), stringResource(R.string.habit_stat_current_streak), Modifier.weight(1f))
        Stat(state.bestStreak.toString(), stringResource(R.string.habit_stat_best_streak), Modifier.weight(1f))
        Stat(
            state.monthPercent?.let { stringResource(R.string.habit_stat_percent, it) }
                ?: stringResource(R.string.habit_stat_none),
            stringResource(R.string.habit_stat_this_month),
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.x12),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.x4),
    ) {
        Text(value, style = TodoTheme.type.displayStat, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthCard(state: HabitDetailState.Loaded, color: Color, actions: HabitDetailActions) {
    val locale = currentLocale()
    Column(
        Modifier
            .detailCard()
            .padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                monthTitle(state.month, locale),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            MonthArrow(R.drawable.ic_chevron_left, R.string.month_previous, state.canGoBack, actions.previousMonth)
            MonthArrow(R.drawable.ic_chevron_right, R.string.month_next, state.canGoForward, actions.nextMonth)
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                state.weeks.first().forEachIndexed { i, _ ->
                    val day = weekdayAt(state.weeks, i)
                    Text(
                        day.getDisplayName(TextStyle.NARROW, locale),
                        modifier = Modifier.weight(1f),
                        style = TodoTheme.type.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            state.weeks.forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                    week.forEach { slot ->
                        if (slot == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            DayCell(
                                day = slot.date.dayOfMonth,
                                state = slot.state,
                                color = color,
                                label = dayLabel(slot),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Legend()
    }
}

@Composable
private fun MonthArrow(icon: Int, description: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(icon),
            contentDescription = stringResource(description),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else TodoTheme.colors.textDisabled,
        )
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x16)) {
        LegendItem(R.drawable.ic_check, R.string.legend_done, TodoTheme.colors.doneFg)
        LegendItem(R.drawable.ic_skip_forward, R.string.legend_skipped, MaterialTheme.colorScheme.onSurfaceVariant)
        LegendItem(R.drawable.ic_x, R.string.legend_missed, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegendItem(icon: Int, label: Int, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.x4))
        Text(stringResource(label), style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun dayLabel(day: WeekDay): String {
    val date = day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(currentLocale()))
    val res = when (day.state) {
        WeekMarkState.Done -> R.string.day_done
        WeekMarkState.Skipped -> R.string.day_skipped
        WeekMarkState.Missed -> R.string.day_missed
        WeekMarkState.Today -> R.string.day_today
        WeekMarkState.Scheduled -> R.string.day_scheduled
        WeekMarkState.Off -> R.string.day_off
    }
    return stringResource(res, date)
}

/** The weekday of column [i]: read from any date in that column. */
private fun weekdayAt(weeks: List<List<WeekDay?>>, i: Int): DayOfWeek =
    weeks.firstNotNullOf { it[i] }.date.dayOfWeek

private fun monthTitle(month: YearMonth, locale: Locale): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
