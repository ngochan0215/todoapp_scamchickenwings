package com.scamchickenwings.todoapp.ui.report.stickers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.DaySticker
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.FilterChip
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.LegendItem
import com.scamchickenwings.todoapp.ui.components.MonthCalendar
import com.scamchickenwings.todoapp.ui.components.SmallSticker
import com.scamchickenwings.todoapp.ui.components.StickerDayCell
import com.scamchickenwings.todoapp.ui.components.StickerDayState
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun StickerPageRoute(onBack: () -> Unit, viewModel: StickerPageViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StickerPageScreen(
        state = state,
        onBack = onBack,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onFilter = viewModel::showOnly,
        onPick = viewModel::pick,
    )
}

/**
 * S12: every sticker of a month on its day (G09, E08). The layout is Figma's "Year heatmap" (habit chips,
 * a card, the tapped day under it) with the month card of S07 in place of the year grid.
 */
@Composable
fun StickerPageScreen(
    state: StickerPageState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onFilter: (Long?) -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = onBack, title = stringResource(R.string.stickers_title)) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            val margin = Modifier.padding(horizontal = Spacing.screenMargin)
            when (state) {
                StickerPageState.Loading -> Unit
                StickerPageState.Failed -> EmptyState(
                    title = stringResource(R.string.stickers_title),
                    body = stringResource(R.string.error_generic),
                    modifier = margin,
                )
                StickerPageState.Empty -> EmptyState(
                    title = stringResource(R.string.stickers_empty_title),
                    body = stringResource(R.string.stickers_empty_body),
                    modifier = margin,
                )
                is StickerPageState.Loaded -> {
                    if (state.habits.size > 1) HabitChips(state.habits, state.filter, onFilter)
                    MonthTotal(state.total, margin)
                    StickerCalendar(state, onPreviousMonth, onNextMonth, onPick, margin)
                    if (state.selected != null) {
                        DayCard(state.selected, state.today, margin)
                    } else {
                        Text(
                            stringResource(R.string.stickers_pick_hint),
                            modifier = margin,
                            style = TodoTheme.type.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** "All habits", then one chip per habit; scrolls sideways past the screen margin. */
@Composable
private fun HabitChips(habits: List<Habit>, filter: Long?, onFilter: (Long?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        FilterChip(stringResource(R.string.stickers_all_habits), selected = filter == null, onClick = { onFilter(null) })
        habits.forEach { habit -> FilterChip(habit.name, selected = habit.id == filter, onClick = { onFilter(habit.id) }) }
    }
}

@Composable
private fun MonthTotal(total: Int, modifier: Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        Text(
            total.toString(),
            modifier = Modifier.alignByBaseline(),
            style = TodoTheme.type.displayStat,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            pluralStringResource(R.plurals.stickers_this_page, total),
            modifier = Modifier.alignByBaseline(),
            style = TodoTheme.type.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StickerCalendar(
    state: StickerPageState.Loaded,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    MonthCalendar(
        month = state.month,
        weeks = state.weeks,
        dateOf = StickerDay::date,
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
        onPrevious = onPrevious,
        onNext = onNext,
        modifier = modifier,
        legend = {
            LegendItem(R.drawable.ic_x, stringResource(R.string.stickers_legend_missed), MaterialTheme.colorScheme.onSurfaceVariant)
        },
    ) { day, cell ->
        val future = day.date > state.today
        val isSelected = day.date == state.selected?.date
        val label = spokenDay(day, state.today)
        StickerDayCell(
            day = day.date.dayOfMonth,
            state = when {
                future -> StickerDayState.Future
                day.date == state.today -> StickerDayState.Today
                day.due > 0 && day.done == 0 -> StickerDayState.Missed
                else -> StickerDayState.Plain
            },
            stickers = day.stickers.map { it.sticker() },
            selected = isSelected,
            modifier = cell
                .clip(TodoTheme.shapes.dayCell)
                .then(if (future) Modifier else Modifier.clickable { onPick(day.date) })
                .clearAndSetSemantics {
                    contentDescription = label
                    if (!future) {
                        role = Role.Button
                        selected = isSelected
                        onClick { onPick(day.date); true }
                    }
                },
        )
    }
}

/** The tapped day: how much was done, then each sticker with its habit's name. */
@Composable
private fun DayCard(day: StickerDay, today: LocalDate, modifier: Modifier) {
    Column(
        modifier.detailCard().padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        Text(
            formatFullDate(day.date),
            modifier = Modifier.semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(daySummary(day, today), style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        day.stickers.forEach { habit ->
            HabitLine(habit.name) { SmallSticker(habit.sticker(), 24.dp) }
        }
        day.skipped.forEach { habit ->
            HabitLine(stringResource(R.string.stickers_day_skipped, habit.name)) {
                Icon(
                    painterResource(R.drawable.ic_skip_forward),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp).padding(3.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitLine(text: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        mark()
        Spacer(Modifier.width(Spacing.x12))
        Text(text, style = TodoTheme.type.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun Habit.sticker() = DaySticker(HabitIcon.fromKey(icon), StickerColor.fromHex(color))

@Composable
private fun daySummary(day: StickerDay, today: LocalDate): String = when {
    day.due == 0 -> stringResource(R.string.stickers_day_nothing_due)
    day.date == today && day.done < day.due -> pluralStringResource(R.plurals.stickers_day_so_far, day.due, day.done, day.due)
    else -> pluralStringResource(R.plurals.stickers_day_done, day.due, day.done, day.due)
}

/** What TalkBack says for a cell: "16 December 2026, 4 of 4 habits done". */
@Composable
private fun spokenDay(day: StickerDay, today: LocalDate): String {
    val date = day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(currentLocale()))
    return if (day.date > today) date else stringResource(R.string.stickers_day_spoken, date, daySummary(day, today))
}

@Composable
private fun formatFullDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
