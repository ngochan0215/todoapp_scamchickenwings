package com.scamchickenwings.todoapp.ui

import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.ui.focus.FocusEvent
import com.scamchickenwings.todoapp.ui.focus.FocusState
import com.scamchickenwings.todoapp.ui.focus.FocusViewModel
import com.scamchickenwings.todoapp.ui.todo.edit.TodoEditViewModel
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G04 and G05, from tap to database and back. */
class BreakAndFocusViewModelsTest : ViewModelTest() {
    private fun focusOn(habit: Long? = null, todo: Long? = null) =
        FocusViewModel(args("habitId" to habit, "todoId" to todo), focus.repository, habits, todos, ticker, clock)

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
}
