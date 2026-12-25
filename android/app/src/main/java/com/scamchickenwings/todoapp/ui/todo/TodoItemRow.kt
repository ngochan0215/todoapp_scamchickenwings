package com.scamchickenwings.todoapp.ui.todo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.TodoCheckState
import com.scamchickenwings.todoapp.ui.components.TodoRow
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.LocalDate

/** One todo as a [TodoRow] with its deadline tag, on S04 and on Today (S02). */
@Composable
fun TodoItemRow(
    item: TodoListItem,
    today: LocalDate,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = deadlineTag(item, today)
    TodoRow(
        title = item.todo.title,
        check = when (item.status) {
            TodoStatus.OPEN -> TodoCheckState.Open
            TodoStatus.OVERDUE -> TodoCheckState.Overdue
            TodoStatus.DONE -> TodoCheckState.Done
        },
        onClick = onOpen,
        onToggle = onToggle,
        meta = tag?.let { (text, tone) -> { DeadlineTag(text, tone) } },
        modifier = modifier,
    )
}
