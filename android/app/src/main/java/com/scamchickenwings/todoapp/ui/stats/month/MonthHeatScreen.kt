package com.scamchickenwings.todoapp.ui.stats.month

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.stats.DayResult
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.LegendItem
import com.scamchickenwings.todoapp.ui.components.MonthCalendar
import com.scamchickenwings.todoapp.ui.components.dashedOutline
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun MonthHeatRoute(onBack: () -> Unit, viewModel: MonthHeatViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MonthHeatScreen(state, onBack, viewModel::previousMonth, viewModel::nextMonth, viewModel::select)
}

/** S12 */
@Composable
fun MonthHeatScreen(
    state: MonthHeatState,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars.
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = onBack, title = stringResource(R.string.month_title)) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            when (state) {
                MonthHeatState.Loading -> Unit
                MonthHeatState.Failed -> EmptyState(
                    title = stringResource(R.string.month_title),
                    body = stringResource(R.string.error_generic),
                )
                MonthHeatState.Empty -> EmptyState(
                    title = stringResource(R.string.report_empty_title),
                    body = stringResource(R.string.month_empty_body),
                )
                is MonthHeatState.Loaded -> {
                    MonthTotal(state)
                    MonthCalendar(
                        month = state.month,
                        weeks = state.weeks,
                        dateOf = HeatDay::date,
                        canGoBack = state.canGoBack,
                        canGoForward = state.canGoForward,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        legend = {
                            LegendItem(R.drawable.ic_check, stringResource(R.string.month_legend_all), TodoTheme.colors.doneFg)
                            Text(
                                stringResource(R.string.month_legend_part),
                                style = TodoTheme.type.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    ) { day, modifier ->
                        HeatCell(day, state.today, day == state.selected, { onSelect(day.date) }, modifier)
                    }
                    SelectedDay(state)
                }
            }
        }
    }
}

@Composable
private fun MonthTotal(state: MonthHeatState.Loaded) {
    val total = state.total
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.x12)) {
        Text(
            total.percent?.let { stringResource(R.string.habit_stat_percent, it) } ?: stringResource(R.string.habit_stat_none),
            modifier = Modifier.alignByBaseline(),
            style = TodoTheme.type.displayStat,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            if (total.due == 0) {
                stringResource(R.string.report_nothing_due)
            } else {
                pluralStringResource(R.plurals.report_done_of_due, total.due, total.done, total.due)
            },
            modifier = Modifier.weight(1f).alignByBaseline(),
            style = TodoTheme.type.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One day: white when nothing was done, soft green when some was, with a small bar for how much, and
 * solid with a tick when everything was, so nothing rests on the shade alone. A day with nothing due
 * is the bare number.
 */
@Composable
private fun HeatCell(day: HeatDay, today: LocalDate, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val shape = TodoTheme.shapes.dayCell
    val (done, due) = day.completion
    val future = day.date > today
    val label = heatLabel(day, today)
    val content = when {
        day.allDone -> MaterialTheme.colorScheme.surface
        future || due == 0 -> TodoTheme.colors.textDisabled
        else -> MaterialTheme.colorScheme.onSurface
    }
    val fill = when {
        day.allDone -> TodoTheme.colors.doneFg
        done > 0 -> TodoTheme.colors.doneContainer
        else -> Color.Transparent
    }
    val edge = when {
        selected -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
        day.date == today && !day.allDone -> Modifier.dashedOutline(TodoTheme.colors.scheduleFg, 10.dp)
        due > 0 && !day.allDone -> Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        else -> Modifier
    }
    Column(
        modifier
            .height(Spacing.minTouchTarget)
            .clip(shape)
            .background(fill)
            .then(edge)
            .then(if (future) Modifier else Modifier.selectable(selected = selected, onClick = onSelect))
            .clearAndSetSemantics {
                contentDescription = label
                if (!future) {
                    this.selected = selected
                    onClick { onSelect(); true }
                }
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day.date.dayOfMonth.toString(), style = TodoTheme.type.labelDefault, color = content)
        if (day.allDone) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
        } else if (due > 0) {
            ShareBar(done.toFloat() / due)
        }
    }
}

/** How much of the day was done, in the tick's place. */
@Composable
private fun ShareBar(share: Float) {
    val shape = TodoTheme.shapes.cell
    // As tall as the tick, so the day numbers line up.
    Box(Modifier.size(width = 24.dp, height = 14.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(shape).background(MaterialTheme.colorScheme.outlineVariant)) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(TodoTheme.colors.doneFg))
        }
    }
}

@Composable
private fun heatLabel(day: HeatDay, today: LocalDate): String {
    val date = day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(currentLocale()))
    val (done, due) = day.completion
    return when {
        day.date > today -> date
        due == 0 -> stringResource(R.string.week_frame_nothing_due, date)
        day.date == today -> pluralStringResource(R.plurals.week_frame_today, due, date, done, due)
        else -> pluralStringResource(R.plurals.week_frame_progress, due, date, done, due)
    }
}

/** The chosen day's habits, or how to choose one. */
@Composable
private fun SelectedDay(state: MonthHeatState.Loaded) {
    val day = state.selected
    if (day == null) {
        Text(
            stringResource(R.string.month_pick_day),
            style = TodoTheme.type.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val (done, due) = day.completion
    Column(Modifier.detailCard().padding(top = Spacing.x16)) {
        Column(Modifier.semantics(mergeDescendants = true) {}.padding(horizontal = Spacing.x16).padding(bottom = Spacing.x16)) {
            Text(
                formatDueDate(day.date, state.today),
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (due == 0) {
                    stringResource(R.string.report_nothing_due)
                } else {
                    pluralStringResource(R.plurals.month_day_done, due, done, due)
                },
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.selectedHabits.forEach { item ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HeatHabitRow(item, isToday = day.date == state.today)
        }
    }
}

@Composable
private fun HeatHabitRow(item: HeatHabit, isToday: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (icon, text, tint) = when (item.result) {
        DayResult.COMPLETED -> Triple(R.drawable.ic_check, R.string.legend_done, TodoTheme.colors.doneFg)
        DayResult.SKIPPED -> Triple(R.drawable.ic_skip_forward, R.string.legend_skipped, muted)
        // Today is not over, so nothing is missed yet.
        else -> if (isToday) {
            Triple(R.drawable.ic_clock, R.string.month_not_done_yet, TodoTheme.colors.scheduleFg)
        } else {
            Triple(R.drawable.ic_x, R.string.legend_missed, muted)
        }
    }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(HabitIcon.fromKey(item.habit.icon), StickerColor.fromHex(item.habit.color))
        Text(
            item.habit.name,
            modifier = Modifier.weight(1f),
            style = TodoTheme.type.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        LegendItem(icon, stringResource(text), tint)
    }
}
