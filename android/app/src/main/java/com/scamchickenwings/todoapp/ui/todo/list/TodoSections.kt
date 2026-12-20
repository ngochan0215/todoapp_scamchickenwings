package com.scamchickenwings.todoapp.ui.todo.list

import com.scamchickenwings.todoapp.domain.model.Todo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class TodoStatus { OPEN, OVERDUE, DONE }

/** [doneTime] is the local time it was done, set only for [TodoStatus.DONE]. */
data class TodoListItem(val todo: Todo, val status: TodoStatus, val doneTime: LocalTime? = null)

sealed interface TodoSectionKey {
    data object Overdue : TodoSectionKey
    data class Day(val date: LocalDate) : TodoSectionKey
    data object NoDeadline : TodoSectionKey
}

data class TodoSection(val key: TodoSectionKey, val items: List<TodoListItem>) {
    /** "How much is left" in the section header: open and overdue todos. */
    val openCount: Int get() = items.count { it.status != TodoStatus.DONE }
}

/**
 * S04's date groups (docs/design README §5.4): Overdue, then one group per day from today on, then No
 * deadline. Pure Kotlin so the rules are unit-tested.
 */
object TodoSections {
    /**
     * Todos done today stay in their group, struck through, so the tick can be undone; older done
     * todos leave the list (the Done filter, B10, will show them). One done today with a past
     * deadline sits under today. Each group lists open todos by deadline, a time before no time,
     * then the done ones in the order they were done.
     */
    fun group(todos: List<Todo>, now: LocalDateTime, zone: ZoneId): List<TodoSection> {
        val today = now.toLocalDate()
        val items = todos.mapNotNull { todo ->
            if (todo.isDone) {
                val doneAt = todo.doneAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
                if (doneAt == null || doneAt.toLocalDate() != today) null
                else TodoListItem(todo, TodoStatus.DONE, doneAt.toLocalTime())
            } else {
                val overdue = todo.isOverdue(today, now.toLocalTime())
                TodoListItem(todo, if (overdue) TodoStatus.OVERDUE else TodoStatus.OPEN)
            }
        }
        return items
            .groupBy { keyOf(it, today) }
            .map { (key, list) -> TodoSection(key, list.sortedWith(ItemOrder)) }
            .sortedWith(compareBy<TodoSection> { rank(it.key) }.thenBy { (it.key as? TodoSectionKey.Day)?.date })
    }

    private fun keyOf(item: TodoListItem, today: LocalDate): TodoSectionKey {
        val due = item.todo.dueDate
        return when {
            item.status == TodoStatus.OVERDUE -> TodoSectionKey.Overdue
            due == null -> TodoSectionKey.NoDeadline
            else -> TodoSectionKey.Day(maxOf(due, today))
        }
    }

    private fun rank(key: TodoSectionKey): Int = when (key) {
        TodoSectionKey.Overdue -> 0
        is TodoSectionKey.Day -> 1
        TodoSectionKey.NoDeadline -> 2
    }

    private val ItemOrder: Comparator<TodoListItem> =
        compareBy<TodoListItem> { it.status == TodoStatus.DONE }
            .thenBy(nullsLast()) { it.doneTime }
            .thenBy(nullsLast()) { it.todo.dueDate }
            .thenBy(nullsLast()) { it.todo.dueTime }
            .thenBy { it.todo.id }
}
