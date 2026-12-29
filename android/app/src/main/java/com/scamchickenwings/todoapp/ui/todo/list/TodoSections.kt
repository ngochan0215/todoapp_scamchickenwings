package com.scamchickenwings.todoapp.ui.todo.list

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

enum class TodoStatus { OPEN, OVERDUE, DONE }

/**
 * [doneAt] is the local time it was done, set only for [TodoStatus.DONE]. [showDoneDate] makes the
 * row's tag say the day ("Done Tue 1 Dec") instead of only the time, in a group about another day.
 */
data class TodoListItem(
    val todo: Todo,
    val status: TodoStatus,
    val doneAt: LocalDateTime? = null,
    val showDoneDate: Boolean = false,
)

sealed interface TodoSectionKey {
    data object Overdue : TodoSectionKey

    /** One day, from today to [TodoSections.DAYS_AHEAD] - 1 days ahead. */
    data class Day(val date: LocalDate) : TodoSectionKey

    /** A week or more ahead: the rest of this month ("Later in December"), or a later month. */
    data class Month(val month: YearMonth) : TodoSectionKey

    data object NoDeadline : TodoSectionKey

    /** Sorted by priority (B11). */
    data class Priority(val priority: TodoPriority) : TodoSectionKey

    /** One category's screen (B15): every done todo in it, whenever that was. */
    data object Done : TodoSectionKey

    /** The Done filter: todos done on [date]. */
    data class DoneOn(val date: LocalDate) : TodoSectionKey

    /** A day picked with "Jump to a day": the todos done that day, then those due that day. */
    data class JumpDone(val date: LocalDate) : TodoSectionKey

    data class JumpDue(val date: LocalDate) : TodoSectionKey
}

data class TodoSection(val key: TodoSectionKey, val items: List<TodoListItem>) {
    /** "How much is left" in the section header: open and overdue todos. */
    val openCount: Int get() = items.count { it.status != TodoStatus.DONE }
}

/**
 * S04's groups (docs/design README §5.4 and the Figma proposal "S04 Todos · Proposal: long lists and
 * history"). Pure Kotlin so the rules are unit-tested.
 */
object TodoSections {
    /** Days from today that get a group of their own; later deadlines are grouped by month. */
    const val DAYS_AHEAD = 7

    /**
     * The default list: Overdue, one group per day for a week, then one per month, then No deadline.
     * Todos done today stay in their group, struck through, so the tick can be undone; older done
     * todos leave the list (the Done filter shows them). One done today with a past deadline sits
     * under today. Each group lists open todos by deadline, a time before no time, then the done ones
     * in the order they were done.
     */
    fun group(todos: List<Todo>, now: LocalDateTime, zone: ZoneId): List<TodoSection> {
        val today = now.toLocalDate()
        val items = todos.mapNotNull { todo ->
            if (todo.isDone) {
                val doneAt = todo.doneAt(zone)
                if (doneAt == null || doneAt.toLocalDate() != today) null
                else TodoListItem(todo, TodoStatus.DONE, doneAt)
            } else {
                itemOf(todo, now)
            }
        }
        return items
            .groupBy { keyOf(it, today) }
            .map { (key, list) -> TodoSection(key, list.sortedWith(ItemOrder)) }
            .sortedWith(compareBy<TodoSection> { rank(it.key) }.thenBy { firstDayOf(it.key) })
    }

    /**
     * B11: the same todos sorted by priority, highest first. Each group lists its todos by deadline,
     * those without one last, then the done ones.
     */
    fun byPriority(sections: List<TodoSection>): List<TodoSection> =
        sections
            .flatMap { it.items }
            .groupBy { it.todo.priority }
            .toSortedMap(compareByDescending { it })
            .map { (priority, list) -> TodoSection(TodoSectionKey.Priority(priority), list.sortedWith(ItemOrder)) }

    /** The Done filter (B10) as a history: one group per day a todo was done, newest first. */
    fun history(todos: List<Todo>, zone: ZoneId): List<TodoSection> =
        todos
            .mapNotNull { todo ->
                val doneAt = todo.doneAt(zone)
                if (todo.isDone && doneAt != null) TodoListItem(todo, TodoStatus.DONE, doneAt) else null
            }
            .sortedWith(compareByDescending<TodoListItem> { it.doneAt }.thenByDescending { it.todo.id })
            .groupBy { checkNotNull(it.doneAt).toLocalDate() }
            .map { (date, list) -> TodoSection(TodoSectionKey.DoneOn(date), list) }

    /** One category (B15): its open todos in the groups of [group], then all its done ones, newest first. */
    fun category(todos: List<Todo>, now: LocalDateTime, zone: ZoneId): List<TodoSection> {
        val today = now.toLocalDate()
        val done = history(todos, zone).flatMap { it.items }
            .map { it.copy(showDoneDate = it.doneAt?.toLocalDate() != today) }
        return group(todos.filterNot { it.isDone }, now, zone) +
            listOfNotNull(done.takeIf { it.isNotEmpty() }?.let { TodoSection(TodoSectionKey.Done, it) })
    }

    /**
     * A day picked on the calendar: what was done that day, then what was due that day, whatever
     * happened to it. A todo both done and due that day is listed once, under done.
     */
    fun day(todos: List<Todo>, day: LocalDate, now: LocalDateTime, zone: ZoneId): List<TodoSection> {
        val (doneThatDay, rest) = todos.partition { it.isDone && it.doneAt(zone)?.toLocalDate() == day }
        val done = doneThatDay
            .map { TodoListItem(it, TodoStatus.DONE, it.doneAt(zone)) }
            .sortedWith(compareBy<TodoListItem> { it.doneAt }.thenBy { it.todo.id })
        val due = rest
            .filter { it.dueDate == day }
            .map { todo ->
                if (todo.isDone) TodoListItem(todo, TodoStatus.DONE, todo.doneAt(zone), showDoneDate = true)
                else itemOf(todo, now)
            }
            .sortedWith(ItemOrder)
        return listOfNotNull(
            done.takeIf { it.isNotEmpty() }?.let { TodoSection(TodoSectionKey.JumpDone(day), it) },
            due.takeIf { it.isNotEmpty() }?.let { TodoSection(TodoSectionKey.JumpDue(day), it) },
        )
    }

    /**
     * Today's todos on S02 (C03): overdue first, oldest deadline first, then those due today by time,
     * then every todo done today in the order it was done, struck through so the tick can be undone.
     * A todo done today counts for today whatever its deadline, so the list and the counts agree.
     */
    fun today(todos: List<Todo>, now: LocalDateTime, zone: ZoneId): List<TodoListItem> {
        val today = now.toLocalDate()
        return todos
            .mapNotNull { todo ->
                when {
                    todo.isDone -> todo.doneAt(zone)
                        ?.takeIf { it.toLocalDate() == today }
                        ?.let { TodoListItem(todo, TodoStatus.DONE, it) }
                    todo.dueDate != null && todo.dueDate <= today -> itemOf(todo, now)
                    else -> null
                }
            }
            .sortedWith(compareBy<TodoListItem> { it.status.ordinalForToday() }.then(ItemOrder))
    }

    private fun TodoStatus.ordinalForToday(): Int = when (this) {
        TodoStatus.OVERDUE -> 0
        TodoStatus.OPEN -> 1
        TodoStatus.DONE -> 2
    }

    private fun itemOf(todo: Todo, now: LocalDateTime): TodoListItem {
        val overdue = todo.isOverdue(now.toLocalDate(), now.toLocalTime())
        return TodoListItem(todo, if (overdue) TodoStatus.OVERDUE else TodoStatus.OPEN)
    }

    private fun Todo.doneAt(zone: ZoneId): LocalDateTime? =
        doneAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }

    private fun keyOf(item: TodoListItem, today: LocalDate): TodoSectionKey {
        val due = item.todo.dueDate
        return when {
            item.status == TodoStatus.OVERDUE -> TodoSectionKey.Overdue
            due == null -> TodoSectionKey.NoDeadline
            due < today.plusDays(DAYS_AHEAD.toLong()) -> TodoSectionKey.Day(maxOf(due, today))
            else -> TodoSectionKey.Month(YearMonth.from(due))
        }
    }

    private fun rank(key: TodoSectionKey): Int = when (key) {
        TodoSectionKey.Overdue -> 0
        is TodoSectionKey.Day, is TodoSectionKey.Month -> 1
        TodoSectionKey.NoDeadline -> 2
        else -> 3
    }

    /** Orders day and month groups by time: a month's group comes after the days ahead in it. */
    private fun firstDayOf(key: TodoSectionKey): LocalDate? = when (key) {
        is TodoSectionKey.Day -> key.date
        is TodoSectionKey.Month -> key.month.atEndOfMonth()
        else -> null
    }

    private val ItemOrder: Comparator<TodoListItem> =
        compareBy<TodoListItem> { it.status == TodoStatus.DONE }
            .thenBy(nullsLast()) { it.doneAt }
            .thenBy(nullsLast()) { it.todo.dueDate }
            .thenBy(nullsLast()) { it.todo.dueTime }
            .thenBy { it.todo.id }
}
