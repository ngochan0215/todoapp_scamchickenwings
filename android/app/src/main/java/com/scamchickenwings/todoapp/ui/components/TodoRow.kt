package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.label

enum class TodoCheckState { Open, Overdue, Done }

/** Deadline tag tones (Figma "Deadline tag"): blue is the schedule pen, red the overdue pen. */
enum class DeadlineTone { Today, Later, Overdue, Done }

/**
 * Figma "Todo checkbox": a 24 dp square in a 48 dp touch target, left of the row. Overdue keeps the
 * open box with a red outline; the row's tag carries the word, so colour is never alone.
 */
@Composable
fun TodoCheckbox(
    state: TodoCheckState,
    description: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = TodoTheme.shapes.cell
    val done = state == TodoCheckState.Done
    Box(
        modifier
            .size(Spacing.minTouchTarget)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val box = Modifier.size(24.dp).clip(shape)
        if (done) {
            Box(box.background(TodoTheme.colors.doneFg), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.surface,
                )
            }
        } else {
            val edge = if (state == TodoCheckState.Overdue) TodoTheme.colors.overdueFg else MaterialTheme.colorScheme.outline
            Box(box.background(MaterialTheme.colorScheme.surface).border(2.dp, edge, shape))
        }
    }
}

/** Figma "Deadline tag": icon plus text in the status colour. */
@Composable
fun DeadlineTag(text: String, tone: DeadlineTone, modifier: Modifier = Modifier) {
    val (icon, color) = when (tone) {
        DeadlineTone.Today -> R.drawable.ic_clock to TodoTheme.colors.scheduleFg
        DeadlineTone.Later -> R.drawable.ic_calendar to TodoTheme.colors.scheduleFg
        DeadlineTone.Overdue -> R.drawable.ic_circle_alert to TodoTheme.colors.overdueFg
        DeadlineTone.Done -> R.drawable.ic_check to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier.padding(vertical = Spacing.x4),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Text(text, style = TodoTheme.type.labelSmall, color = color)
    }
}

/**
 * Figma "Priority tag" (B08): High is an amber pill with a flag; Medium and Low are a plain flag and
 * word. The word is always there, so the level never rests on colour.
 */
@Composable
fun PriorityTag(priority: TodoPriority, modifier: Modifier = Modifier) {
    val high = priority == TodoPriority.HIGH
    val color = if (high) TodoTheme.colors.attentionFg else MaterialTheme.colorScheme.onSurfaceVariant
    val word = stringResource(priority.label)
    val spoken = stringResource(R.string.todo_priority_spoken, word)
    val pill = if (high) {
        Modifier
            .background(TodoTheme.colors.attentionContainer, TodoTheme.shapes.control)
            .padding(horizontal = Spacing.x8)
    } else {
        Modifier
    }
    Row(
        modifier
            .then(pill)
            .padding(vertical = Spacing.x4)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.x4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_flag), contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Text(word, style = TodoTheme.type.labelSmall, color = color)
    }
}

/** B13: the days a todo comes back on. */
@Composable
fun RepeatTag(days: String, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.todo_repeats_spoken, days)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.padding(vertical = Spacing.x4).clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.x4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_repeat), contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Text(days, style = TodoTheme.type.labelSmall, color = color)
    }
}

/**
 * Figma "Todo row": a flat white card with the box, the title, then when it is due. Tap the row to
 * open it, tap the box to finish it. [meta] holds the tags under the title.
 */
@Composable
fun TodoRow(
    title: String,
    check: TodoCheckState,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    meta: (@Composable () -> Unit)? = null,
) {
    val done = check == TodoCheckState.Done
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(TodoTheme.shapes.page)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .padding(start = Spacing.x4, end = Spacing.x12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TodoCheckbox(state = check, description = title, onToggle = onToggle)
        Column(
            Modifier.weight(1f).padding(vertical = Spacing.x12),
            verticalArrangement = Arrangement.spacedBy(Spacing.x4),
        ) {
            Text(
                title,
                style = if (done) TodoTheme.type.bodyLargeDone else TodoTheme.type.bodyLarge,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (meta != null) {
                // Wraps, so long dates and large fonts push a tag to the next line instead of clipping it.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) { meta() }
            }
        }
    }
}

/** A row-shaped placeholder while Today loads (Figma "Today – loading"). */
@Composable
fun TodoRowPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(TodoTheme.colors.sunken, TodoTheme.shapes.page),
    )
}
