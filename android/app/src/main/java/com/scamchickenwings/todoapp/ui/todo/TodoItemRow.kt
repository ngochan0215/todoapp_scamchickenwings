package com.scamchickenwings.todoapp.ui.todo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.PriorityTag
import com.scamchickenwings.todoapp.ui.components.RepeatTag
import com.scamchickenwings.todoapp.ui.components.TodoCheckState
import com.scamchickenwings.todoapp.ui.components.TodoRow
import com.scamchickenwings.todoapp.ui.habit.daysText
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.LocalDate

/**
 * One todo as a [TodoRow] with its tags, on S04 and on Today (S02): the deadline, its priority (B08)
 * unless that is the usual medium, and the days it repeats on (B13).
 */
@Composable
fun TodoItemRow(
    item: TodoListItem,
    today: LocalDate,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = deadlineTag(item, today)
    // A done todo has nothing left to rank or repeat: its next one is a row of its own.
    val open = item.status != TodoStatus.DONE
    val showPriority = open && item.todo.priority != TodoPriority.MEDIUM
    val repeatDays = item.todo.repeatDaysMask.takeIf { open }
    TodoRow(
        title = item.todo.title,
        check = when (item.status) {
            TodoStatus.OPEN -> TodoCheckState.Open
            TodoStatus.OVERDUE -> TodoCheckState.Overdue
            TodoStatus.DONE -> TodoCheckState.Done
        },
        onClick = onOpen,
        onToggle = onToggle,
        meta = if (tag == null && !showPriority && repeatDays == null) {
            null
        } else {
            {
                tag?.let { (text, tone) -> DeadlineTag(text, tone) }
                if (showPriority) PriorityTag(item.todo.priority)
                repeatDays?.let { RepeatTag(daysText(it)) }
            }
        },
        modifier = modifier,
    )
}
