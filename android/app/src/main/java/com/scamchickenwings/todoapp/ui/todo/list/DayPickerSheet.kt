package com.scamchickenwings.todoapp.ui.todo.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.DayCell
import com.scamchickenwings.todoapp.ui.components.LegendItem
import com.scamchickenwings.todoapp.ui.components.MonthCalendar
import com.scamchickenwings.todoapp.ui.habit.WeekMarkState
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * "Jump to a day" on the Done filter (Figma "Todos – Done, pick a day"): S07's month card, with the
 * days a todo was done marked in the done colour. Tapping a day up to today shows that day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerSheet(
    state: DayPickerState,
    onPick: (LocalDate) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = TodoTheme.shapes.sheet.copy(bottomStart = ZeroCorner, bottomEnd = ZeroCorner),
        // The M3 default (surfaceContainerLow) is the sunken tone here: sheets sit above the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            // Higher than the screen when the phone is on its side.
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x32),
        ) {
            Text(
                stringResource(R.string.todo_jump_to_day),
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.x16))
            MonthCalendar(
                month = state.month,
                weeks = state.weeks,
                dateOf = PickDay::date,
                canGoBack = state.canGoBack,
                canGoForward = state.canGoForward,
                onPrevious = onPrevious,
                onNext = onNext,
                legend = {
                    LegendItem(R.drawable.ic_check, stringResource(R.string.todo_legend_done_day), TodoTheme.colors.doneFg)
                },
            ) { day, modifier ->
                val pickable = day.date <= state.today
                DayCell(
                    day = day.date.dayOfMonth,
                    state = when {
                        day.hasDone -> WeekMarkState.Done
                        day.date == state.today -> WeekMarkState.Today
                        else -> WeekMarkState.Off
                    },
                    color = TodoTheme.colors.doneContainer,
                    label = pickLabel(day),
                    modifier = if (pickable) {
                        modifier
                            .clip(TodoTheme.shapes.dayCell)
                            .clickable(role = Role.Button) { onPick(day.date) }
                    } else {
                        modifier
                    },
                )
            }
        }
    }
}

@Composable
private fun pickLabel(day: PickDay): String {
    val date = day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(currentLocale()))
    return stringResource(if (day.hasDone) R.string.todo_day_has_done else R.string.todo_day_plain, date)
}

private val ZeroCorner = CornerSize(0.dp)
