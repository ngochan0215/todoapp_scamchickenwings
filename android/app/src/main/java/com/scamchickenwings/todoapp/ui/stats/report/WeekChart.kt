package com.scamchickenwings.todoapp.ui.stats.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.stats.DayCompletion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate

private val PlotHeight = 120.dp
private val BarWidth = 20.dp

/**
 * E03: one bar per day, as high as the share of that day's habits that were done, with "2/4" above
 * it. The track is the whole day; a day with nothing due, or still ahead, has no track and says "–".
 */
@Composable
fun WeekChart(days: List<DayCompletion>, today: LocalDate, modifier: Modifier = Modifier) {
    val letters = stringArrayResource(R.array.weekday_letters)
    val names = stringArrayResource(R.array.weekday_names)
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            days.forEach { day ->
                val index = day.date.dayOfWeek.value - 1
                DayBar(day, letters[index], names[index], day.date == today, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayBar(day: DayCompletion, letter: String, name: String, isToday: Boolean, modifier: Modifier) {
    val (done, due) = day.completion
    val spoken = when {
        due == 0 -> stringResource(R.string.week_frame_nothing_due, name)
        isToday -> pluralStringResource(R.plurals.week_frame_today, due, name, done, due)
        else -> pluralStringResource(R.plurals.week_frame_progress, due, name, done, due)
    }
    Column(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.x4),
    ) {
        Text(
            if (due == 0) stringResource(R.string.habit_stat_none) else stringResource(R.string.counter, done, due),
            style = TodoTheme.type.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Column {
            Box(Modifier.fillMaxWidth().height(PlotHeight), contentAlignment = Alignment.BottomCenter) {
                if (due > 0) {
                    Box(
                        Modifier.width(BarWidth).fillMaxHeight().clip(TodoTheme.shapes.bar).background(TodoTheme.colors.sunken),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .width(BarWidth)
                                .fillMaxHeight(done.toFloat() / due)
                                .clip(TodoTheme.shapes.bar)
                                .background(TodoTheme.colors.doneFg),
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        // Today is blue and bold, like the date text elsewhere.
        Text(
            letter,
            style = if (isToday) TodoTheme.type.labelDefault else TodoTheme.type.labelSmall,
            color = if (isToday) TodoTheme.colors.scheduleFg else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
