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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.stats.Comeback
import com.scamchickenwings.todoapp.domain.stats.Milestone
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.DayCell
import com.scamchickenwings.todoapp.ui.components.FocusRow
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.LegendItem
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.MilestoneSticker
import com.scamchickenwings.todoapp.ui.components.MonthCalendar
import com.scamchickenwings.todoapp.ui.components.MoreMenu
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.CheckInSheet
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
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import com.scamchickenwings.todoapp.ui.todo.formatTimes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HabitDetailRoute(onBack: () -> Unit, onEdit: (Long) -> Unit, onFocus: (Long) -> Unit, viewModel: HabitDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val duration = context.snackbarDuration()
            when (event) {
                HabitDetailEvent.Archived -> onBack()
                HabitDetailEvent.Counted -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.habit_counted),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = duration,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoCheckIn()
                }
                is HabitDetailEvent.Failed ->
                    snackbar.showSnackbar(resources.getString(event.error.checkInMessage), duration = duration)
            }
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
            retry = viewModel::retry,
            edit = { (state as? HabitDetailState.Loaded)?.let { onEdit(it.habit.id) } },
            focus = { (state as? HabitDetailState.Loaded)?.let { onFocus(it.habit.id) } },
            delete = viewModel::delete,
            archive = viewModel::archive,
            checkIn = { viewModel.checkIn() },
            checkInWithNote = { viewModel.checkIn(it) },
            skip = viewModel::skip,
            undoCheckIn = viewModel::undoCheckIn,
            previousMonth = viewModel::previousMonth,
            nextMonth = viewModel::nextMonth,
        ),
    )
}

class HabitDetailActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val edit: () -> Unit,
    /** G04 */
    val focus: () -> Unit,
    val delete: () -> Unit,
    val archive: () -> Unit,
    val checkIn: () -> Unit,
    val checkInWithNote: (String) -> Unit,
    val skip: (String) -> Unit,
    val undoCheckIn: () -> Unit,
    val previousMonth: () -> Unit,
    val nextMonth: () -> Unit,
)

@Composable
fun HabitDetailScreen(state: HabitDetailState, snackbar: SnackbarHostState, actions: HabitDetailActions) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val loaded = state as? HabitDetailState.Loaded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(onBack = actions.back) {
                if (loaded != null) {
                    MoreMenu(onEdit = actions.edit, onDelete = { confirmDelete = true }, onArchive = actions.archive)
                }
            }
        },
        bottomBar = {
            if (loaded != null) BottomActions(loaded, actions, onSkip = { showSheet = true })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitDetailState.Loading, HabitDetailState.Gone -> Unit
                HabitDetailState.Failed -> LoadFailedBanner(actions.retry, Modifier.padding(horizontal = Spacing.screenMargin))
                is HabitDetailState.Loaded -> DetailBody(state, actions)
            }
        }
    }

    // Opened by "Skip today": the sheet also takes a note, or checks in instead (P04).
    if (showSheet && loaded != null && (loaded.stamp == StampState.Due || loaded.stamp == StampState.Partial)) {
        CheckInSheet(
            name = loaded.habit.name,
            subtitle = stringResource(
                R.string.check_in_today_streak_subtitle,
                formatDueDate(loaded.today, loaded.today),
                pluralStringResource(R.plurals.habit_streak_days, loaded.currentStreak, loaded.currentStreak),
            ),
            onCheckIn = { showSheet = false; actions.checkInWithNote(it) },
            onSkip = { showSheet = false; actions.skip(it) },
            onDismiss = { showSheet = false },
        )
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

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            ScheduleLine(R.drawable.ic_repeat, scheduleText(habit, state.today, short = false))
            habit.startTime?.let { ScheduleLine(R.drawable.ic_clock, formatTimes(it, habit.endTime)) }
            state.remindTime?.let {
                ScheduleLine(R.drawable.ic_bell, stringResource(R.string.habit_reminder_at, formatTime(it)))
            }
        }

        TodayBanner(state)

        if (!habit.isArchived) FocusRow(actions.focus)

        StatsCard(state)

        MilestonesCard(state.milestones, color.color)

        MonthCard(state, color.color, actions)
    }
}

/** When the habit is on, and when it reminds (D01), in the schedule blue. */
@Composable
private fun ScheduleLine(icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = TodoTheme.colors.scheduleFg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.x8))
        Text(text, style = TodoTheme.type.labelDefault, color = TodoTheme.colors.scheduleFg)
    }
}

/**
 * What today's buttons do: check in, or +1 on a habit counted several times a day (A16), with "Skip
 * today" under it (A13); take a check-in or a skip back. Nothing on a day off.
 */
@Composable
private fun BottomActions(state: HabitDetailState.Loaded, actions: HabitDetailActions, onSkip: () -> Unit) {
    when (state.stamp) {
        StampState.Due, StampState.Partial -> ActionBar {
            CheckInButton(state, actions.checkIn)
            TextActionButton(
                stringResource(R.string.habit_skip_today),
                onClick = onSkip,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        StampState.Done -> ActionBar {
            SecondaryButton(stringResource(R.string.habit_undo_today), onClick = actions.undoCheckIn)
        }
        StampState.Skipped -> ActionBar {
            if (state.onBreak) CheckInButton(state, actions.checkIn)
            else SecondaryButton(stringResource(R.string.habit_undo_skip), onClick = actions.undoCheckIn)
        }
        StampState.NotToday -> Unit
    }
}

@Composable
private fun CheckInButton(state: HabitDetailState.Loaded, onCheckIn: () -> Unit) {
    val target = state.habit.targetCount
    PrimaryButton(
        if (target > 1) {
            stringResource(R.string.habit_add_one, state.todayCount, target)
        } else {
            stringResource(R.string.habit_check_in_today)
        },
        onClick = onCheckIn,
    )
}

/** "Checked in today at 07:40" or "Skipped today", then today's note (A14) when there is one. */
@Composable
private fun TodayBanner(state: HabitDetailState.Loaded) {
    val text = when (state.stamp) {
        StampState.Done ->
            state.checkedInAt?.let { stringResource(R.string.habit_checked_in_at, formatTime(it)) }
        // Not done until the target: the count, not "Checked in" (A16).
        StampState.Partial -> stringResource(R.string.habit_partial_today, state.todayCount, state.habit.targetCount)
        StampState.Skipped -> stringResource(if (state.onBreak) R.string.break_habit_today else R.string.habit_skipped_today)
        else -> null
    } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
        Banner(text, BannerTone.Info)
        state.todayNote?.let { note ->
            Text(
                stringResource(R.string.habit_today_note, note),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Current streak, best streak and this month's rate (Figma S07 "Stats"), then the comeback line (G11). */
@Composable
private fun StatsCard(state: HabitDetailState.Loaded) {
    Column(Modifier.detailCard().padding(1.dp)) {
        Row {
            Stat(state.currentStreak.toString(), stringResource(R.string.habit_stat_current_streak), Modifier.weight(1f))
            Stat(state.bestStreak.toString(), stringResource(R.string.habit_stat_best_streak), Modifier.weight(1f))
            Stat(
                state.monthPercent?.let { stringResource(R.string.habit_stat_percent, it) }
                    ?: stringResource(R.string.habit_stat_none),
                stringResource(R.string.habit_stat_this_month),
                Modifier.weight(1f),
            )
        }
        state.comeback?.let { ComebackLine(it, state.today) }
    }
}

/** "Best: 23 days. Start again today." after a broken streak, so the 0 above is not the last word. */
@Composable
private fun ComebackLine(comeback: Comeback, today: LocalDate) {
    val best = pluralStringResource(R.plurals.comeback_best, comeback.bestStreak, comeback.bestStreak)
    val start = when (comeback.startAgainOn) {
        today -> stringResource(R.string.comeback_today)
        today.plusDays(1) -> stringResource(R.string.comeback_tomorrow)
        else -> stringResource(
            R.string.comeback_on,
            stringArrayResource(R.array.weekday_names)[comeback.startAgainOn.dayOfWeek.value - 1],
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_flame),
            contentDescription = null,
            tint = TodoTheme.colors.attentionFg,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(Spacing.x8))
        Text(
            stringResource(R.string.comeback_line, best, start),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** G10: a sticker for 7, 30 and 100 completed days in a row; the ones ahead are empty slots. */
@Composable
private fun MilestonesCard(milestones: List<Milestone>, color: Color) {
    Column(
        Modifier.detailCard().padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Text(
            stringResource(R.string.milestones_title),
            modifier = Modifier.semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row {
            milestones.forEach { milestone ->
                val spoken = if (milestone.earned) {
                    stringResource(R.string.milestone_spoken_earned, milestone.days)
                } else {
                    pluralStringResource(R.plurals.milestone_spoken_left, milestone.daysLeft, milestone.days, milestone.daysLeft)
                }
                Column(
                    Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.x8),
                ) {
                    MilestoneSticker(milestone.days, milestone.earned, color)
                    Text(
                        if (milestone.earned) {
                            stringResource(R.string.milestone_earned)
                        } else {
                            pluralStringResource(R.plurals.milestone_left, milestone.daysLeft, milestone.daysLeft)
                        },
                        style = TodoTheme.type.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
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
        Text(
            label,
            style = TodoTheme.type.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MonthCard(state: HabitDetailState.Loaded, color: Color, actions: HabitDetailActions) {
    MonthCalendar(
        month = state.month,
        weeks = state.weeks,
        dateOf = WeekDay::date,
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
        onPrevious = actions.previousMonth,
        onNext = actions.nextMonth,
        legend = {
            LegendItem(R.drawable.ic_check, stringResource(R.string.legend_done), TodoTheme.colors.doneFg)
            LegendItem(R.drawable.ic_skip_forward, stringResource(R.string.legend_skipped), MaterialTheme.colorScheme.onSurfaceVariant)
            LegendItem(R.drawable.ic_x, stringResource(R.string.legend_missed), MaterialTheme.colorScheme.onSurfaceVariant)
        },
    ) { slot, modifier ->
        DayCell(
            day = slot.date.dayOfMonth,
            state = slot.state,
            color = color,
            label = dayLabel(slot),
            modifier = modifier,
        )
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

