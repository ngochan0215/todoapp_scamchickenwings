package com.scamchickenwings.todoapp.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import java.time.LocalDate
import java.time.LocalTime

private const val DAY_MS = 86_400_000L

/**
 * P07: the themed Material date picker (the design has no frame of its own). [earliest] greys out the
 * days before it. With [onClear], a third button removes the date, e.g. "No date" on a todo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoDatePickerDialog(
    selected: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    earliest: LocalDate? = null,
    clearLabel: String? = null,
    onClear: (() -> Unit)? = null,
) {
    // The picker works in UTC milliseconds at midnight.
    val earliestMs = earliest?.let { it.toEpochDay() * DAY_MS }
    val selectable = remember(earliestMs) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = earliestMs == null || utcTimeMillis >= earliestMs
            override fun isSelectableYear(year: Int) = earliest == null || year >= earliest.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = selected.toEpochDay() * DAY_MS,
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / DAY_MS)) } ?: onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { DismissButtons(clearLabel, onClear, onDismiss) },
    ) {
        DatePicker(state = pickerState)
    }
}

/** P06: the themed Material time picker, in 24-hour or 12-hour time as the phone is set. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoTimePickerDialog(
    selected: LocalTime,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    clearLabel: String? = null,
    onClear: (() -> Unit)? = null,
) {
    val pickerState = rememberTimePickerState(
        initialHour = selected.hour,
        initialMinute = selected.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(pickerState.hour, pickerState.minute)) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = { DismissButtons(clearLabel, onClear, onDismiss) },
        text = {
            // Material's default fills the selected AM/PM with the tertiary (amber) colour, which this
            // app keeps for priority and warnings; selected controls here are ink, like the Segment.
            TimePicker(
                state = pickerState,
                colors = TimePickerDefaults.colors(
                    periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.primary,
                    periodSelectorSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    )
}

@Composable
private fun DismissButtons(clearLabel: String?, onClear: (() -> Unit)?, onDismiss: () -> Unit) {
    Row {
        if (clearLabel != null && onClear != null) {
            TextButton(onClick = onClear) { Text(clearLabel) }
        }
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    }
}
