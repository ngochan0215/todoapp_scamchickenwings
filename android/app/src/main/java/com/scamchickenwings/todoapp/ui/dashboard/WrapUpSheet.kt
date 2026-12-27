package com.scamchickenwings.todoapp.ui.dashboard

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.SwitchRow
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.formatDue
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * P12 "Wrap up today" (G01): a summary of the day, then today's open and overdue todos with a switch
 * each, all on, to move to tomorrow. [onTearOff] gets the ids switched on (none for "Just tear off").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrapUpSheet(
    today: LocalDate,
    state: DashboardState.Loaded,
    onTearOff: (moveIds: List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val open = state.todos.filter { it.status != TodoStatus.DONE }
    // The ids switched off; a todo that appears while the sheet is open starts switched on.
    var kept by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val moveIds = open.map { it.todo.id }.filterNot { it in kept }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = TodoTheme.shapes.sheet.copy(bottomStart = ZeroCorner, bottomEnd = ZeroCorner),
        // The M3 default (surfaceContainerLow) is the sunken tone here: sheets sit above the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x16),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            Text(
                stringResource(R.string.tear_off_title),
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(summary(today, state), style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (open.isEmpty()) {
                Text(
                    stringResource(if (state.todoProgress.done > 0) R.string.tear_off_nothing_left_all_done else R.string.tear_off_nothing_left),
                    style = TodoTheme.type.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryButton(stringResource(R.string.tear_off_today), onClick = { onTearOff(emptyList()) })
                return@Column
            }
            Column {
                SectionHeader(
                    title = stringResource(R.string.tear_off_move_header),
                    trailing = pluralStringResource(R.plurals.today_n_todos, open.size, open.size),
                )
                open.forEach { item ->
                    val id = item.todo.id
                    SwitchRow(
                        label = item.todo.title,
                        support = moveText(item, today),
                        icon = moveIcon(item, today),
                        checked = id !in kept,
                        onCheckedChange = { on -> kept = if (on) kept - id else kept + id },
                    )
                }
            }
            if (moveIds.isEmpty()) {
                PrimaryButton(stringResource(R.string.tear_off_today), onClick = { onTearOff(emptyList()) })
            } else {
                PrimaryButton(
                    pluralStringResource(R.plurals.tear_off_and_move, moveIds.size, moveIds.size),
                    onClick = { onTearOff(moveIds) },
                )
                SecondaryButton(stringResource(R.string.tear_off_just), onClick = { onTearOff(emptyList()) })
            }
            Text(
                stringResource(R.string.tear_off_hint),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Thursday, 17 Dec · 2 of 4 stickers · 1 todo done"; the stickers part only on a day with habits. */
@Composable
private fun summary(today: LocalDate, state: DashboardState.Loaded): String {
    val locale = currentLocale()
    val date = today.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMM"), locale))
    val habits = state.progress
    val stickers = if (state.habits.isEmpty()) null else stringResource(R.string.tear_off_stickers, habits.done, habits.done + habits.left)
    val done = state.todoProgress.done
    val todos = stringResource(R.string.tear_off_todos_done, pluralStringResource(R.plurals.today_n_todos, done, done))
    return listOfNotNull(date, stickers, todos).joinToString(" · ")
}

/** "Overdue, Wed 16 Dec", "Today, 14:00 → tomorrow, 14:00" or "Today → tomorrow". */
@Composable
private fun moveText(item: TodoListItem, today: LocalDate): String {
    val due = item.todo.dueDate ?: today
    val time = item.todo.dueTime
    return when {
        due < today -> stringResource(R.string.todo_overdue_since, formatDue(due, item.todo.deadlineTime, today))
        time != null -> stringResource(R.string.tear_off_move_at, formatTime(time))
        else -> stringResource(R.string.tear_off_move)
    }
}

/** Figma: circle-alert for overdue, clock for a todo with a time, calendar for one without. */
private fun moveIcon(item: TodoListItem, today: LocalDate): Int = when {
    (item.todo.dueDate ?: today) < today -> R.drawable.ic_circle_alert
    item.todo.dueTime != null -> R.drawable.ic_clock
    else -> R.drawable.ic_calendar
}

private val ZeroCorner = CornerSize(0.dp)
