package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.WeekMarkState
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * A habit on the Habits screen (Figma "Habit card"): icon tile, name, schedule, today's stamp and
 * this week's marks. Tapping the card opens the habit; tapping the stamp checks in.
 */
@Composable
fun HabitCard(
    name: String,
    icon: HabitIcon,
    color: StickerColor,
    schedule: String,
    stamp: StampState,
    week: List<WeekDay>,
    onClick: () -> Unit,
    onToggleStamp: () -> Unit,
    modifier: Modifier = Modifier,
    /** Today's check-ins and the target (A16); only shown while the stamp is partial. */
    doneCount: Int = 0,
    target: Int = 1,
) {
    val shape = TodoTheme.shapes.page
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.x16),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, color)
            Spacer(Modifier.width(Spacing.x12))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = TodoTheme.type.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(schedule, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(Spacing.x8))
            HabitStamp(
                state = stamp,
                color = color.color,
                label = if (stamp == StampState.Partial) {
                    stringResource(R.string.stamp_partial, name, doneCount, target)
                } else {
                    stringResource(stamp.label, name)
                },
                onToggle = onToggleStamp,
                count = stringResource(R.string.stamp_count, doneCount, target),
            )
        }
        Spacer(Modifier.height(Spacing.x12))
        WeekRow(week, color)
    }
}

@Composable
fun IconTile(icon: HabitIcon, color: StickerColor, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(TodoTheme.shapes.dayCell).background(color.color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon.drawable),
            contentDescription = null,
            tint = TodoTheme.colors.stickerOn,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun WeekRow(week: List<WeekDay>, color: StickerColor) {
    val letters = stringArrayResource(R.array.weekday_letters)
    val names = stringArrayResource(R.array.weekday_names)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEach { day ->
            val index = day.date.dayOfWeek.value - 1
            val spoken = stringResource(day.state.label, names[index])
            Column(
                Modifier.clearAndSetSemantics { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(letters[index], style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.x4))
                WeekMark(day.state, color.color)
            }
        }
    }
}

private val StampState.label: Int
    get() = when (this) {
        StampState.Due -> R.string.stamp_due
        StampState.Done -> R.string.stamp_done
        StampState.Partial -> R.string.stamp_due
        StampState.Skipped -> R.string.stamp_skipped
        StampState.NotToday -> R.string.stamp_not_today
    }

private val WeekMarkState.label: Int
    get() = when (this) {
        WeekMarkState.Done -> R.string.week_mark_done
        WeekMarkState.Skipped -> R.string.week_mark_skipped
        WeekMarkState.Missed -> R.string.week_mark_missed
        WeekMarkState.Today -> R.string.week_mark_today
        WeekMarkState.Scheduled -> R.string.week_mark_scheduled
        WeekMarkState.Off -> R.string.week_mark_off
    }
