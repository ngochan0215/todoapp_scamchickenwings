package com.scamchickenwings.todoapp.ui.todo.list

import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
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
        assertEquals(LocalTime.of(9, 0), done.doneTime)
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
}
