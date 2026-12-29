package com.scamchickenwings.todoapp.ui.todo.list

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoSectionsTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val today = LocalDate.of(2026, 12, 17)
    private val now = LocalDateTime.of(today, LocalTime.of(15, 0))

    private fun todo(
        id: Long,
        due: LocalDate? = null,
        time: LocalTime? = null,
        doneAt: LocalDateTime? = null,
    ) = Todo(
        id = id,
        title = "Todo $id",
        description = null,
        priority = TodoPriority.MEDIUM,
        dueDate = due,
        dueTime = time,
        repeatDaysMask = null,
        isDone = doneAt != null,
        doneAt = doneAt?.atZone(zone)?.toInstant()?.toEpochMilli(),
    )

    private fun group(vararg todos: Todo) = TodoSections.group(todos.toList(), now, zone)

    private fun List<TodoSection>.shape() = map { section -> section.key to section.items.map { it.todo.id } }

    @Test
    fun `groups go overdue, then each day from today, then no deadline`() {
        val sections = group(
            todo(1, due = null),
            todo(2, due = today.plusDays(2)),
            todo(3, due = today),
            todo(4, due = today.minusDays(1)),
            todo(5, due = today.plusDays(1)),
        )
        assertEquals(
            listOf(
                TodoSectionKey.Overdue to listOf(4L),
                TodoSectionKey.Day(today) to listOf(3L),
                TodoSectionKey.Day(today.plusDays(1)) to listOf(5L),
                TodoSectionKey.Day(today.plusDays(2)) to listOf(2L),
                TodoSectionKey.NoDeadline to listOf(1L),
            ),
            sections.shape(),
        )
    }

    @Test
    fun `a todo due earlier today is overdue, one due later today is not`() {
        val sections = group(todo(1, today, LocalTime.of(14, 0)), todo(2, today, LocalTime.of(17, 0)), todo(3, today))
        assertEquals(
            listOf(TodoSectionKey.Overdue to listOf(1L), TodoSectionKey.Day(today) to listOf(2L, 3L)),
            sections.shape(),
        )
        assertEquals(TodoStatus.OVERDUE, sections[0].items.single().status)
    }

    @Test
    fun `overdue is oldest first and a day lists timed todos before untimed ones`() {
        val sections = group(
            todo(1, today.minusDays(1)),
            todo(2, today.minusDays(3)),
            todo(3, today.plusDays(1)),
            todo(4, today.plusDays(1), LocalTime.of(18, 0)),
            todo(5, today.plusDays(1), LocalTime.of(9, 0)),
        )
        assertEquals(listOf(2L, 1L), sections[0].items.map { it.todo.id })
        assertEquals(listOf(5L, 4L, 3L), sections[1].items.map { it.todo.id })
    }

    @Test
    fun `todos done today stay in their group after the open ones, older done todos leave`() {
        val sections = group(
            todo(1, today, doneAt = now.withHour(9)),
            todo(2, today),
            todo(3, today, doneAt = now.minusDays(1)),
            todo(4, null, doneAt = now.withHour(8)),
        )
        assertEquals(
            listOf(TodoSectionKey.Day(today) to listOf(2L, 1L), TodoSectionKey.NoDeadline to listOf(4L)),
            sections.shape(),
        )
        val done = sections[0].items.last()
        assertEquals(TodoStatus.DONE, done.status)
        assertEquals(now.withHour(9), done.doneAt)
        assertEquals(1, sections[0].openCount)
    }

    @Test
    fun `a todo done today with a past deadline sits under today, not overdue`() {
        val sections = group(todo(1, today.minusDays(2), doneAt = now.withHour(10)))
        assertEquals(listOf(TodoSectionKey.Day(today) to listOf(1L)), sections.shape())
        assertEquals(0, sections.single().openCount)
    }

    @Test
    fun `no todos means no groups`() {
        assertEquals(emptyList<TodoSection>(), group())
    }

    @Test
    fun `a week ahead gets a group per day, then the rest of the month, then each month`() {
        val sections = group(
            todo(1, today.plusDays(6)),
            todo(2, today.plusDays(7)),
            todo(3, LocalDate.of(2026, 12, 31)),
            todo(4, LocalDate.of(2027, 1, 5)),
            todo(5, LocalDate.of(2027, 3, 1)),
            todo(6, null),
        )
        assertEquals(
            listOf(
                TodoSectionKey.Day(today.plusDays(6)) to listOf(1L),
                TodoSectionKey.Month(YearMonth.of(2026, 12)) to listOf(2L, 3L),
                TodoSectionKey.Month(YearMonth.of(2027, 1)) to listOf(4L),
                TodoSectionKey.Month(YearMonth.of(2027, 3)) to listOf(5L),
                TodoSectionKey.NoDeadline to listOf(6L),
            ),
            sections.shape(),
        )
    }

    @Test
    fun `near the end of a month the week ahead runs into the next one`() {
        val lateDecember = LocalDateTime.of(2026, 12, 28, 9, 0)
        val sections = TodoSections.group(
            listOf(todo(1, LocalDate.of(2027, 1, 3)), todo(2, LocalDate.of(2027, 1, 4))),
            lateDecember,
            zone,
        )
        assertEquals(
            listOf(
                TodoSectionKey.Day(LocalDate.of(2027, 1, 3)) to listOf(1L),
                TodoSectionKey.Month(YearMonth.of(2027, 1)) to listOf(2L),
            ),
            sections.shape(),
        )
    }

    @Test
    fun `the history groups done todos by the day they were done, newest first`() {
        val sections = TodoSections.history(
            listOf(
                todo(1, doneAt = now.minusDays(1).withHour(8)),
                todo(2, doneAt = now.withHour(9)),
                todo(3, doneAt = now.minusDays(1).withHour(20)),
                todo(4, due = today),
                todo(5, doneAt = now.minusDays(18)),
            ),
            zone,
        )
        assertEquals(
            listOf(
                TodoSectionKey.DoneOn(today) to listOf(2L),
                TodoSectionKey.DoneOn(today.minusDays(1)) to listOf(3L, 1L),
                TodoSectionKey.DoneOn(today.minusDays(18)) to listOf(5L),
            ),
            sections.shape(),
        )
    }

    @Test
    fun `a picked day lists what was done then, then what was due, each todo once`() {
        val day = today.minusDays(18)
        val sections = TodoSections.day(
            listOf(
                todo(1, due = day, doneAt = day.atTime(20, 0)),
                todo(2, doneAt = day.atTime(10, 0)),
                todo(3, due = day, doneAt = day.plusDays(2).atTime(9, 0)),
                todo(4, due = day),
            ),
            day,
            now,
            zone,
        )
        assertEquals(
            listOf(
                TodoSectionKey.JumpDone(day) to listOf(2L, 1L),
                TodoSectionKey.JumpDue(day) to listOf(4L, 3L),
            ),
            sections.shape(),
        )
        val due = sections[1].items
        assertEquals(TodoStatus.OVERDUE, due[0].status)
        assertTrue(due[1].showDoneDate)
        assertFalse(sections[0].items[0].showDoneDate)
    }

    @Test
    fun `today lists overdue oldest first, then due today by time, then done today`() {
        val items = TodoSections.today(
            listOf(
                todo(1, due = today),
                todo(2, due = today, time = LocalTime.of(17, 0)),
                todo(3, due = today.minusDays(1)),
                todo(4, due = today.minusDays(3)),
                todo(5, due = today, time = LocalTime.of(9, 0)), // passed: overdue
                todo(6, due = today, doneAt = now.withHour(11)),
                todo(7, due = today.minusDays(2), doneAt = now.withHour(8)),
            ),
            now,
            zone,
        )
        assertEquals(listOf(4L, 3L, 5L, 2L, 1L, 7L, 6L), items.map { it.todo.id })
        assertEquals(
            listOf(TodoStatus.OVERDUE, TodoStatus.OVERDUE, TodoStatus.OVERDUE, TodoStatus.OPEN, TodoStatus.OPEN, TodoStatus.DONE, TodoStatus.DONE),
            items.map { it.status },
        )
    }

    @Test
    fun `today leaves out later and undated todos, and those done before today`() {
        val items = TodoSections.today(
            listOf(
                todo(1, due = today.plusDays(1)),
                todo(2, due = null),
                todo(3, due = today, doneAt = now.minusDays(1)),
                // Done today ahead of its deadline: it still counts for today.
                todo(4, due = today.plusDays(5), doneAt = now.withHour(10)),
                todo(5, due = null, doneAt = now.withHour(12)),
            ),
            now,
            zone,
        )
        assertEquals(listOf(4L, 5L), items.map { it.todo.id })
    }

    @Test
    fun `by priority goes high to low, each by deadline, undated then done last`() {
        fun Todo.with(priority: TodoPriority) = copy(priority = priority)
        val sections = TodoSections.byPriority(
            group(
                todo(1, today.plusDays(40)).with(TodoPriority.HIGH),
                todo(2, today).with(TodoPriority.LOW),
                todo(3, null).with(TodoPriority.HIGH),
                todo(4, today.minusDays(1)).with(TodoPriority.HIGH),
                todo(5, today, doneAt = now.withHour(9)).with(TodoPriority.HIGH),
            ),
        )
        assertEquals(
            listOf(
                TodoSectionKey.Priority(TodoPriority.HIGH) to listOf(4L, 1L, 3L, 5L),
                TodoSectionKey.Priority(TodoPriority.LOW) to listOf(2L),
            ),
            sections.shape(),
        )
    }

    @Test
    fun `a category lists open todos by group, then all done ones, newest first`() {
        val sections = TodoSections.category(
            listOf(
                todo(1, doneAt = now.minusDays(9)),
                todo(2, doneAt = now.withHour(8)),
                todo(3, today),
                todo(4),
            ),
            now,
            zone,
        )
        assertEquals(
            listOf(
                TodoSectionKey.Day(today) to listOf(3L),
                TodoSectionKey.NoDeadline to listOf(4L),
                TodoSectionKey.Done to listOf(2L, 1L),
            ),
            sections.shape(),
        )
        assertEquals(listOf(false, true), sections.last().items.map { it.showDoneDate })
    }
}
