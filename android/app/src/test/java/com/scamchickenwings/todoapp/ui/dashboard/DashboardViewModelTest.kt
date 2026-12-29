package com.scamchickenwings.todoapp.ui.dashboard

import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S02: the day's page, its stamps and boxes, the evening tear-off, and midnight. */
class DashboardViewModelTest : ViewModelTest() {
    private fun dashboard() = DashboardViewModel(habits, settings, todos, breaks, focus.repository, clock, today, ticker)

    private fun add(title: String, date: LocalDate? = monday, time: LocalTime? = null) =
        await { todos.create(TodoDraft(title = title, dueDate = date, dueTime = time)) }

    @Test fun `the clear page, then habits and todos count up to all done`() {
        val vm = dashboard()
        val state = vm.state.watch()
        val events = vm.events.record()
        val empty = state.loaded<DashboardState.Loaded>()
        assertTrue(empty.isEmpty)
        assertFalse(empty.allDone)

        val water = newHabit("Water", target = 2)
        val todo = add("Call")
        fun habit() = state.loaded<DashboardState.Loaded>().habits.single()
        val open = state.loaded<DashboardState.Loaded> { it.habits.size == 1 && it.todos.size == 1 }
        assertFalse(open.isEmpty)
        assertFalse(open.allDone)
        vm.toggle(habit())
        assertEquals(DashboardEvent.CheckedIn(water.id, "Water"), events.next())
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Partial }
        vm.toggle(habit())
        events.next()
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Done && !it.allDone }
        vm.toggleTodo(state.loaded<DashboardState.Loaded>().todos.single())
        assertEquals(DashboardEvent.TodoDone(todo, "Call", null), events.next())
        assertTrue(state.loaded<DashboardState.Loaded> { it.todoProgress.done == 1 }.allDone)

        vm.toggleTodo(state.loaded<DashboardState.Loaded>().todos.single())
        assertEquals(DashboardEvent.TodoReopened, events.next())
        state.loaded<DashboardState.Loaded> { it.todoProgress.left == 1 }
        vm.toggleTodo(state.loaded<DashboardState.Loaded>().todos.single())
        events.next()
        vm.undoTodo(todo)
        state.loaded<DashboardState.Loaded> { it.todoProgress.left == 1 }
        vm.toggle(habit())
        assertEquals(DashboardEvent.Undone, events.next())
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Partial }
        vm.undoCheckIn(water.id)
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Due }
    }

    @Test fun `notes, skipping, and the reasons something is refused`() {
        val habit = newHabit()
        val vm = dashboard()
        val state = vm.state.watch()
        val events = vm.events.record()
        val due = state.loaded<DashboardState.Loaded>().habits.single()
        vm.checkIn(due, "x".repeat(201))
        assertEquals(DashboardEvent.Failed(HabitError.NOTE_TOO_LONG), events.next())
        vm.checkIn(due, "ok")
        assertEquals(DashboardEvent.CheckedIn(habit.id, "Read"), events.next())
        vm.undoCheckIn(habit.id)
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Due }
        vm.skip(due, "")
        assertEquals(DashboardEvent.Skipped(habit.id, "Read"), events.next())
        val skipped = state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Skipped }
        vm.toggle(skipped.habits.single())
        val todo = add("Gone")
        val item = state.loaded<DashboardState.Loaded> { it.todos.size == 1 }.todos.single()
        await { todos.delete(todo) }
        vm.toggleTodo(item)
        assertEquals(DashboardEvent.TodoFailed, events.next())
        breakTable("habit_logs")
        vm.toggle(due)
        assertEquals(DashboardEvent.Failed(null), events.next())
        assertEquals(5, events.all.size) // tapping the skipped one did nothing
    }

    @Test fun `the greeting and the corner follow the clock, and tearing off can be undone`() {
        val id = add("Later")
        val vm = dashboard()
        vm.state.watch().loaded<DashboardState.Loaded>()
        val part = vm.dayPart.watch()
        val corner = vm.tearOff.watch()
        val events = vm.events.record()
        part.await { it == DayPart.of(9) }
        moveTo(monday.atTime(17, 59))
        part.await { it == DayPart.of(17) }
        assertEquals(TearOff.NOT_YET, vm.tearOff.value)
        moveTo(monday.atTime(18, 0))
        corner.await { it == TearOff.READY }
        assertEquals(DayPart.of(18), vm.dayPart.value)

        vm.tearOff(listOf(id))
        val torn = events.next() as DashboardEvent.TornOff
        assertEquals(DashboardEvent.TornOff(monday, mapOf(id to monday), null), torn)
        corner.await { it == TearOff.WRAPPED }
        assertEquals(monday.plusDays(1), await { todos.observeTodo(id).first() }?.dueDate)
        vm.undoTearOff(torn)
        corner.await { it == TearOff.READY }
        assertEquals(monday, await { todos.observeTodo(id).first() }?.dueDate)
        vm.tearOff(emptyList())
        val plain = events.next() as DashboardEvent.TornOff
        assertTrue(plain.moved.isEmpty())
        vm.undoTearOff(plain)
        corner.await { it == TearOff.READY }
    }

    @Test fun `the page turns at midnight and yesterday's todo is overdue`() {
        val habit = newHabit()
        add("Call", time = LocalTime.of(23, 0))
        val vm = dashboard()
        val state = vm.state.watch()
        val page = vm.today.watch()
        vm.toggle(state.loaded<DashboardState.Loaded>().habits.single())
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Done }
        moveTo(monday.plusDays(1).atTime(0, 0))
        page.await { it == monday.plusDays(1) }
        val next = state.loaded<DashboardState.Loaded> { it.overdue == 1 && it.habits.single().state == TileState.Due }
        assertEquals(TodoStatus.OVERDUE, next.todos.single().status)
        vm.toggle(next.habits.single())
        state.loaded<DashboardState.Loaded> { it.habits.single().state == TileState.Done }
        assertEquals(2, await { habits.observeLogsOf(habit.id).first() }.size)
    }

    @Test fun `the week strip follows the setting, a streak shows, and Try again works`() {
        val habit = newHabit(startDate = monday.minusDays(20))
        doneOn(habit, *Array(20) { monday.minusDays(it + 1L) })
        breakTable("habit_logs")
        val vm = dashboard()
        val state = vm.state.watch()
        state.loaded<DashboardState.Failed>()
        repair("habit_logs")
        vm.retry()
        assertEquals(20, state.loaded<DashboardState.Loaded>().streak?.days)
        await { settings.setWeekStartDay(DayOfWeek.SUNDAY) }
        state.loaded<DashboardState.Loaded> { it.week.first().date == monday.minusDays(1) }
    }
}
