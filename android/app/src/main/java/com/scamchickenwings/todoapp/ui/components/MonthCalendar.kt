package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The month card (Figma "Month", S07): the month and its arrows, weekday letters, then [weeks] of
 * day cells. [weeks] comes from `monthWeeks`; [cell] draws one day, usually a [DayCell], and gets the
 * modifier that gives it its column. [legend] goes under the grid.
 */
@Composable
fun <T> MonthCalendar(
    month: YearMonth,
    weeks: List<List<T?>>,
    dateOf: (T) -> LocalDate,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    legend: @Composable RowScope.() -> Unit = {},
    cell: @Composable (T, Modifier) -> Unit,
) {
    val locale = currentLocale()
    Column(
        modifier
            .detailCard()
            .padding(Spacing.x16),
        verticalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                monthTitle(month, locale),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            MonthArrow(R.drawable.ic_chevron_left, R.string.month_previous, canGoBack, onPrevious)
            MonthArrow(R.drawable.ic_chevron_right, R.string.month_next, canGoForward, onNext)
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                repeat(7) { i ->
                    // The weekday of column i, read from any date in that column.
                    val day = dateOf(weeks.firstNotNullOf { it[i] }).dayOfWeek
                    Text(
                        day.getDisplayName(TextStyle.NARROW, locale),
                        modifier = Modifier.weight(1f),
                        style = TodoTheme.type.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            weeks.forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                    week.forEach { slot ->
                        if (slot == null) Spacer(Modifier.weight(1f)) else cell(slot, Modifier.weight(1f))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.x16), content = legend)
    }
}

/** One key under the month grid: an icon and what it means. */
@Composable
fun LegendItem(icon: Int, label: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.x4))
        Text(label, style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

private fun monthTitle(month: YearMonth, locale: Locale): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
