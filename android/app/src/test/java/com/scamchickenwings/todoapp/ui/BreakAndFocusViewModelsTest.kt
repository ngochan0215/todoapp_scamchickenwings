package com.scamchickenwings.todoapp.ui

import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.ui.dashboard.DashboardViewModel
import com.scamchickenwings.todoapp.ui.focus.FocusEvent
import com.scamchickenwings.todoapp.ui.focus.FocusState
import com.scamchickenwings.todoapp.ui.focus.FocusViewModel
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailState
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailViewModel
import com.scamchickenwings.todoapp.ui.habit.edit.HabitEditViewModel
import com.scamchickenwings.todoapp.ui.habit.rest.HabitBreakEvent
import com.scamchickenwings.todoapp.ui.habit.rest.HabitBreakState
import com.scamchickenwings.todoapp.ui.habit.rest.HabitBreakViewModel
import com.scamchickenwings.todoapp.ui.todo.edit.TodoEditViewModel
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G03, G04, G05 and the habit time of G08, from tap to database and back. */
class BreakAndFocusViewModelsTest : ViewModelTest() {
    private fun focusOn(habit: Long? = null, todo: Long? = null) =
        FocusViewModel(args("habitId" to habit, "todoId" to todo), focus.repository, habits, todos, ticker, clock)

    // G03

    @Test fun `a break is planned, changed and ended`() {
        val vm = HabitBreakViewModel(breaks, ticker)
        val state = vm.state.watch()
        val events = vm.events.record()
        val open = state.loaded<HabitBreakState.Loaded>()
        assertNull(open.saved)
        // Tết 2027 starts 53 days after 14 December.
        assertEquals(LocalDate.of(2027, 2, 5), open.tet!!.start)
        vm.use(open.tet!!)
        assertNull(state.loaded<HabitBreakState.Loaded> { it.form == open.tet }.tet)
        vm.setStart(monday)
        vm.setEnd(monday.plusDays(100))
        state.loaded<HabitBreakState.Loaded> { it.errors.isNotEmpty() }
        vm.save()
        vm.setEnd(monday.plusDays(2))
        state.loaded<HabitBreakState.Loaded> { it.errors.isEmpty() && it.canSave }
        vm.save()
        assertEquals(HabitBreakEvent.SAVED, events.next())
        assertTrue(state.loaded<HabitBreakState.Loaded> { it.saved != null }.underWay)
        vm.end()
        assertEquals(HabitBreakEvent.ENDED, events.next())
        state.loaded<HabitBreakState.Loaded> { it.saved == null }
    }

    @Test fun `on a break a habit offers a check-in and Today says so`() {
        val habit = newHabit("Read")
        await { breaks.save(HabitBreak(monday, monday.plusDays(1))) }
        val dashboard = DashboardViewModel(habits, settings, todos, breaks, focus.repository, clock, today, ticker)
        assertEquals(monday.plusDays(1), dashboard.habitBreak.watch().await { it != null }!!.end)
        val vm = HabitDetailViewModel(args("habitId" to habit.id), habits, reminders.repository, breaks, settings, today, ticker)
        val state = vm.state.watch()
        assertTrue(state.loaded<HabitDetailState.Loaded> { it.stamp == StampState.Skipped }.onBreak)
        vm.checkIn()
        assertFalse(state.loaded<HabitDetailState.Loaded> { it.stamp == StampState.Done }.onBreak)
    }

    // G04

    @Test fun `a session for a habit ends with a check-in`() {
        val habit = newHabit("Read")
        val vm = focusOn(habit = habit.id)
        val state = vm.state.watch()
        assertFalse(state.loaded<FocusState.Setup>().countsOne)
        vm.setMinutes(15)
        state.loaded<FocusState.Setup> { it.minutes == 15 }
        vm.start()
        assertEquals(15 * 60_000L, state.loaded<FocusState.On>().leftMs)
        clock.now = clock.now.plusMinutes(15)
        await { focus.repository.refresh() }
        assertTrue(state.loaded<FocusState.On> { it.session.phase == FocusPhase.FOCUS_OVER }.canComplete)
        vm.complete()
        assertEquals(FocusEvent.CHECKED_IN, vm.events.record().next())
        state.loaded<FocusState.On> { !it.canComplete }
        vm.stop()
        state.loaded<FocusState.Setup>()
    }

    @Test fun `opening another todo shows the timer that is on`() {
        val first = await { todos.create(TodoDraft(title = "A")) }
        val second = await { todos.create(TodoDraft(title = "B")) }
        val vm = focusOn(todo = first)
        vm.state.watch().loaded<FocusState.Setup>()
        vm.start()
        val other = focusOn(todo = second).state.watch().loaded<FocusState.On>()
        assertTrue(other.otherAsked)
        assertEquals("A", other.session.target.name)
        assertFalse(focusOn().state.watch().loaded<FocusState.On>().otherAsked)
        vm.stop()
        focusOn().state.watch().loaded<FocusState.Gone>()
    }

    // G05

    @Test fun `a new todo's title fills its date and time when asked`() {
        fun edit(id: Long?) = TodoEditViewModel(args("todoId" to id, "categoryId" to null), todos, reminders.repository, categories, settings, today)
        val vm = edit(null)
        val state = vm.state.watch()
        vm.setTitle("nộp bài thứ 6 9h")
        assertEquals("nộp bài", state.await { it.quickAdd != null }.quickAdd!!.title)
        assertNull("nothing is filled in by itself", vm.state.value.form.dueDate)
        vm.useQuickAdd()
        val form = state.await { it.quickAdd == null }.form
        assertEquals(Triple("nộp bài", monday.plusDays(4), LocalTime.of(9, 0)), Triple(form.title, form.dueDate, form.dueTime))

        val id = await { todos.create(TodoDraft(title = "A")) }
        val old = edit(id)
        old.state.watch().await { !it.loading }
        old.setTitle("nộp bài thứ 6 9h")
        assertNull(old.state.value.quickAdd)
    }

    // G08

    @Test fun `a habit's time moves its end along, and is saved`() {
        val vm = HabitEditViewModel(args("habitId" to null), habits, reminders.repository, settings, today)
        val state = vm.state.watch()
        vm.setName("Gym")
        vm.setStartTime(LocalTime.of(18, 0))
        assertEquals(LocalTime.of(19, 0), vm.state.value.form.suggestedEnd())
        vm.setEndTime(LocalTime.of(17, 0))
        assertTrue(HabitError.END_NOT_AFTER_START in vm.state.value.errors)
        vm.setEndTime(LocalTime.of(19, 30))
        vm.setStartTime(LocalTime.of(17, 0))
        vm.save()
        state.await { it.saved }
        val habit = await { habits.observeHabits().first() }.single()
        assertEquals(LocalTime.of(17, 0) to LocalTime.of(18, 30), habit.startTime to habit.endTime)
    }
}
