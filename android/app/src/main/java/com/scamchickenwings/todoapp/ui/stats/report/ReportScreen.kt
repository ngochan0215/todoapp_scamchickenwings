package com.scamchickenwings.todoapp.ui.stats.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.stats.HabitReport
import com.scamchickenwings.todoapp.domain.stats.WeeklyReport
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.SettingsRow
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.formatDueDate
import java.time.LocalDate

@Composable
fun ReportRoute(onOpenMonth: () -> Unit, onOpenStickers: () -> Unit, viewModel: ReportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReportScreen(state, onLastWeek = viewModel::showLastWeek, onOpenMonth = onOpenMonth, onOpenStickers = onOpenStickers)
}

/** S05 Report. */
@Composable
fun ReportScreen(
    state: ReportState,
    onLastWeek: (Boolean) -> Unit,
    onOpenMonth: () -> Unit,
    onOpenStickers: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(bottom = Spacing.x24),
    ) {
        RootTopBar(title = stringResource(R.string.nav_report))
        when (state) {
            // Room answers within a frame; a blank page avoids a spinner flash.
            ReportState.Loading -> Unit
            ReportState.Failed -> EmptyState(
                title = stringResource(R.string.nav_report),
                body = stringResource(R.string.error_generic),
            )
            is ReportState.Loaded -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.x16)) {
                SegmentedChoice(
                    options = listOf(stringResource(R.string.report_last_week), stringResource(R.string.report_this_week)),
                    selectedIndex = if (state.lastWeek) 0 else 1,
                    onSelect = { onLastWeek(it == 0) },
                )
                if (state.isEmpty) {
                    EmptyState(
                        title = stringResource(R.string.report_empty_title),
                        body = stringResource(R.string.report_empty_body),
                    )
                } else {
                    LoadedBody(state, onOpenMonth)
                }
                StickerPageCard(onOpenStickers)
            }
        }
    }
}

@Composable
private fun LoadedBody(state: ReportState.Loaded, onOpenMonth: () -> Unit) {
    val report = state.report
    if (report.habits.isNotEmpty()) RateCard(report, state.today, onOpenMonth)
    TodosDoneCard(state.todosDone)
    report.best?.let { BestHabitCard(it) }
    if (report.habits.isNotEmpty()) StreaksCard(report.habits)
}

/** The weekly rate (E02) over its seven days (E03). */
@Composable
private fun RateCard(report: WeeklyReport, today: LocalDate, onOpenMonth: () -> Unit) {
    val total = report.total
    Column(
        Modifier.detailCard().padding(start = Spacing.x16, end = Spacing.x16, top = Spacing.x16, bottom = Spacing.x4),
        verticalArrangement = Arrangement.spacedBy(Spacing.x4),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            CardTitle(stringResource(R.string.report_habits_done))
            Text(
                stringResource(
                    R.string.report_range,
                    formatDueDate(report.week.start, today),
                    formatDueDate(report.week.end, today),
                ),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x12)) {
                Text(
                    total.percent?.let { stringResource(R.string.habit_stat_percent, it) }
                        ?: stringResource(R.string.habit_stat_none),
                    modifier = Modifier.alignByBaseline(),
                    style = TodoTheme.type.displayStat,
                    color = MaterialTheme.colorScheme.onSurface,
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
        WeekChart(report.days, today, Modifier.padding(top = Spacing.x12))
        TextActionButton(stringResource(R.string.report_open_month), onOpenMonth)
    }
}

/** E04 */
@Composable
private fun TodosDoneCard(count: Int) {
    Row(
        Modifier.detailCard().semantics(mergeDescendants = true) {}.padding(Spacing.x16),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = TodoTheme.colors.doneFg,
            modifier = Modifier.size(24.dp),
        )
        Text(
            stringResource(R.string.report_todos_done),
            modifier = Modifier.weight(1f),
            style = TodoTheme.type.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(count.toString(), style = TodoTheme.type.displayStat, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** E07 */
@Composable
private fun BestHabitCard(best: HabitReport) {
    Column(
        Modifier.detailCard().semantics(mergeDescendants = true) {}.padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x8), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_trophy),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
            CardTitle(stringResource(R.string.report_best_habit))
        }
        HabitLine(best) {
            pluralStringResource(R.plurals.report_best_days, best.week.due, best.week.done, best.week.due)
        }
    }
}

/** E05: streaks count up to today, whichever week is shown. */
@Composable
private fun StreaksCard(habits: List<HabitReport>) {
    Column(Modifier.detailCard().padding(top = Spacing.x16)) {
        Column(Modifier.padding(horizontal = Spacing.x16)) {
            CardTitle(stringResource(R.string.report_streaks))
            Text(
                stringResource(R.string.report_streaks_hint),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        habits.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HabitLine(item, Modifier.semantics(mergeDescendants = true) {}.padding(Spacing.x16)) {
                stringResource(R.string.report_streak_values, item.currentStreak, item.bestStreak)
            }
        }
    }
}

/** The way into the sticker page (G09), also in an empty week: earlier months may have stickers. */
@Composable
private fun StickerPageCard(onOpenStickers: () -> Unit) {
    Column(Modifier.detailCard().clip(TodoTheme.shapes.page)) {
        SettingsRow(
            label = stringResource(R.string.stickers_title),
            support = stringResource(R.string.stickers_support),
            icon = R.drawable.ic_calendar,
            onClick = onOpenStickers,
        )
    }
}

@Composable
private fun HabitLine(item: HabitReport, modifier: Modifier = Modifier, detail: @Composable () -> String) {
    val habit = item.habit
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.x12)) {
        IconTile(HabitIcon.fromKey(habit.icon), StickerColor.fromHex(habit.color))
        Column(Modifier.weight(1f)) {
            Text(
                habit.name,
                style = TodoTheme.type.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(detail(), style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text,
        modifier = Modifier.semantics { heading() },
        style = TodoTheme.type.headingSection,
        color = MaterialTheme.colorScheme.onSurface,
    )
}
