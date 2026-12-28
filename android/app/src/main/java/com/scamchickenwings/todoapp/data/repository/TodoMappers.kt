package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoPriority

internal fun TodoEntity.toModel() = Todo(
    id = id,
    title = title,
    description = description,
    priority = priority.toPriority(),
    dueDate = dueDate,
    dueTime = dueTime,
    endTime = endTime,
    repeatDaysMask = repeatDaysMask,
    isDone = isDone,
    doneAt = doneAt,
    categoryId = categoryId,
)

internal fun TodoPriority.toColumn(): Int = when (this) {
    TodoPriority.LOW -> TodoEntity.PRIORITY_LOW
    TodoPriority.MEDIUM -> TodoEntity.PRIORITY_MEDIUM
    TodoPriority.HIGH -> TodoEntity.PRIORITY_HIGH
}

// The CHECK trigger keeps priority in 0..2
private fun Int.toPriority(): TodoPriority = when (this) {
    TodoEntity.PRIORITY_LOW -> TodoPriority.LOW
    TodoEntity.PRIORITY_HIGH -> TodoPriority.HIGH
    else -> TodoPriority.MEDIUM
}
