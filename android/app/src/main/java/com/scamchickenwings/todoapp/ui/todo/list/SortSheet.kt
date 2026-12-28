package com.scamchickenwings.todoapp.ui.todo.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.ChoiceRow
import com.scamchickenwings.todoapp.ui.components.OptionSheet

/** P08 (B11): how the list is sorted. A tap applies it and closes the sheet. */
@Composable
fun SortSheet(selected: TodoSort, onSelect: (TodoSort) -> Unit, onDismiss: () -> Unit) {
    OptionSheet(title = stringResource(R.string.todo_sort), onDismiss = onDismiss) {
        Column(Modifier.selectableGroup()) {
            TodoSort.entries.forEach { sort ->
                ChoiceRow(
                    label = stringResource(sort.label),
                    support = stringResource(sort.support),
                    selected = sort == selected,
                    onClick = { onSelect(sort) },
                )
            }
        }
    }
}

internal val TodoSort.label: Int
    get() = when (this) {
        TodoSort.Deadline -> R.string.todo_sort_deadline
        TodoSort.Priority -> R.string.todo_sort_priority
    }

private val TodoSort.support: Int
    get() = when (this) {
        TodoSort.Deadline -> R.string.todo_sort_deadline_support
        TodoSort.Priority -> R.string.todo_sort_priority_support
    }
