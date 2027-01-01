package com.scamchickenwings.todoapp.ui.plan

import androidx.lifecycle.SavedStateHandle
import com.scamchickenwings.todoapp.data.plan.PlanApi
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.PlanRepository
import com.scamchickenwings.todoapp.domain.model.Plan
import com.scamchickenwings.todoapp.domain.model.PlanException
import com.scamchickenwings.todoapp.domain.model.PlanProblem
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.ViewModelTest
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** H01, H03, H06 on a real database; only the server is replaced. */
class PlanViewModelTest : ViewModelTest() {
    private class FakeApi : PlanApi {
        val goals = mutableListOf<String>()
        val devices = mutableListOf<String>()
        var answer: suspend () -> Plan = { error("not set") }

        override suspend fun draft(goal: String, today: LocalDate, zone: ZoneId, language: String, deviceId: String): Plan {
            goals += goal
            devices += deviceId
            return answer()
        }
    }

    private val api = FakeApi()
    private val trip = Plan(
        categoryName = "Phu Quoc trip",
        categoryIcon = "star",
        assumptions = emptyList(),
        todos = listOf(
            PlannedTodo("Book the ferry", dueDate = monday, dueTime = LocalTime.of(10, 0), priority = TodoPriority.HIGH),
            PlannedTodo("Pack swimwear", "And a towel", dueDate = monday.plusDays(2)),
            PlannedTodo("Buy sunscreen"),
        ),
        habits = listOf(
            PlannedHabit("Swim", icon = "droplets", color = "#2EC4B6", daysMask = 127),
            PlannedHabit("Sleep early", icon = "moon", color = "#FF8A3D", daysMask = 31),
        ),
    )

    private fun model(handle: SavedStateHandle = SavedStateHandle()) = PlanViewModel(
        handle,
        PlanRepository(db, api, reminders.settings, categories, todos, habits, LanguageRepository(RuntimeEnvironment.getApplication()), today, clock),
        today,
        settings,
    )

    private fun reviewing(plan: Plan = trip, handle: SavedStateHandle = SavedStateHandle()): PlanViewModel {
        await { reminders.settings.setPlanNoticeAccepted() }
        api.answer = { plan }
        return model(handle).apply {
            setGoal("Phu Quoc in 4 days")
            draft()
            waitUntil("the draft") { state.value.plan != null }
        }
    }

    private fun allTodos() = await { todos.observeTodos().first() }
    private fun allHabits() = await { habits.observeHabits().first() }
    private fun allCategories() = await { categories.observeCategories().first() }

    private fun assertNothingAdded() {
        assertTrue(allTodos().isEmpty())
        assertTrue(allHabits().isEmpty())
        assertTrue(allCategories().isEmpty())
    }

    @Test fun `the first goal is sent only after the notice is accepted`() {
        api.answer = { trip }
        val model = model()
        model.draft() // nothing typed
        model.setGoal("  Phu Quoc in 4 days ")
        model.draft()
        waitUntil("the notice") { model.state.value.askNotice }
        model.declineNotice()
        assertTrue(api.goals.isEmpty())
        model.draft()
        waitUntil("the notice again") { model.state.value.askNotice }
        model.acceptNotice()
        waitUntil("the draft") { model.state.value.plan == trip }
        assertFalse(model.state.value.drafting)
        // Not asked a second time, and the phone keeps its id.
        model.discard()
        model.draft()
        waitUntil("the second draft") { model.state.value.plan == trip }
        assertEquals(listOf("Phu Quoc in 4 days", "Phu Quoc in 4 days"), api.goals)
        assertEquals(1, api.devices.toSet().size)
    }

    @Test fun `rejecting a draft leaves the database unchanged and the goal typed`() {
        val model = reviewing()
        model.discard()
        assertNull(model.state.value.plan)
        assertEquals("Phu Quoc in 4 days", model.state.value.goal)
        assertNothingAdded()
    }

    @Test fun `only the ticked items are added, with their changes`() {
        val model = reviewing()
        model.setTodo(1, trip.todos[1].copy(title = "Pack two swimsuits"))
        model.setTodo(2, trip.todos[2].copy(kept = false))
        model.setHabit(1, trip.habits[1].copy(kept = false))
        model.add()
        waitUntil("added") { model.state.value.added != null }
        val category = allCategories().single()
        assertEquals("Phu Quoc trip", category.name)
        val added = allTodos()
        assertEquals(setOf("Book the ferry", "Pack two swimsuits"), added.map { it.title }.toSet())
        assertTrue(added.all { it.categoryId == category.id })
        val ferry = added.single { it.title == "Book the ferry" }
        assertEquals(monday to LocalTime.of(10, 0), ferry.dueDate to ferry.dueTime)
        assertEquals(TodoPriority.HIGH, ferry.priority)
        val habit = allHabits().single()
        assertEquals("Swim", habit.name)
        assertEquals(monday, habit.startDate)
    }

    @Test fun `if one item fails, none are added`() {
        val model = reviewing()
        breakTable("habit_schedules")
        model.add()
        waitUntil("the failure") { model.state.value.saveFailed }
        repair("habit_schedules")
        assertNothingAdded()
        assertNotNull(model.state.value.plan)
        model.add()
        waitUntil("added") { model.state.value.added != null }
        assertEquals(3, allTodos().size)
        assertEquals(2, allHabits().size)
    }

    @Test fun `undo takes everything back and shows the draft again`() {
        val model = reviewing()
        model.add()
        waitUntil("added") { model.state.value.added != null }
        model.undo()
        waitUntil("undone") { model.state.value.undone }
        assertNull(model.state.value.added)
        assertEquals(trip, model.state.value.plan)
        assertNothingAdded()
    }

    @Test fun `a category with the same name is used again, and undo keeps it`() {
        val id = await { categories.create("phu quoc TRIP", "moon") }
        val model = reviewing()
        model.add()
        waitUntil("added") { model.state.value.added != null }
        assertEquals(3, allCategories().single().total)
        model.undo()
        waitUntil("undone") { model.state.value.undone }
        assertEquals(id, allCategories().single().id)
        assertTrue(allTodos().isEmpty())
    }

    @Test fun `no undo after opening what was added`() {
        val model = reviewing()
        model.add()
        waitUntil("added") { model.state.value.added != null }
        model.opened()
        model.undo()
        assertNotNull(model.state.value.added)
        assertEquals(3, allTodos().size)
    }

    @Test fun `only habits make no category, and an emptied name puts todos in none`() {
        val habitsOnly = reviewing(trip.copy(categoryName = "", todos = emptyList()))
        habitsOnly.add()
        waitUntil("added") { habitsOnly.state.value.added != null }
        assertTrue(allCategories().isEmpty())
        val unnamed = reviewing()
        unnamed.setCategory("  ")
        unnamed.add()
        waitUntil("added") { unnamed.state.value.added != null }
        assertTrue(allCategories().isEmpty())
        assertTrue(allTodos().all { it.categoryId == null })
    }

    @Test fun `a time that passes during the review has to be fixed or unticked`() {
        val model = reviewing()
        moveTo(monday.atTime(11, 0))
        model.add()
        assertEquals(TodoError.TIME_IN_PAST, model.state.value.errorOf(trip.todos[0]))
        assertFalse(model.state.value.canAdd)
        assertNothingAdded()
        model.setTodo(0, trip.todos[0].copy(kept = false))
        assertTrue(model.state.value.canAdd)
        model.add()
        waitUntil("added") { model.state.value.added != null }
        assertEquals(2, allTodos().size)
    }

    @Test fun `nothing ticked cannot be added`() {
        val model = reviewing(trip.copy(todos = trip.todos.take(1), habits = emptyList()))
        model.setTodo(0, trip.todos[0].copy(kept = false))
        model.add()
        assertFalse(model.state.value.saving)
        assertNothingAdded()
    }

    @Test fun `a problem is shown until the goal changes`() {
        val model = reviewing()
        model.discard()
        for (problem in PlanProblem.entries) {
            api.answer = { throw PlanException(problem, "How long?") }
            model.draft()
            waitUntil("$problem") { model.state.value.problem == problem && !model.state.value.drafting }
            assertEquals("How long?", model.state.value.question)
        }
        model.setGoal("Another goal")
        assertNull(model.state.value.problem)
        assertNull(model.state.value.question)
    }

    @Test fun `cancelling drops the answer that comes later`() {
        val model = reviewing()
        model.discard()
        val answer = CompletableDeferred<Plan>()
        api.answer = { answer.await() }
        model.draft()
        waitUntil("drafting") { model.state.value.drafting }
        model.draft() // a second tap asks nothing
        model.cancelDrafting()
        waitUntil("stopped") { !model.state.value.drafting }
        answer.complete(trip)
        waitUntil("idle") { true }
        assertNull(model.state.value.plan)
        assertNull(model.state.value.problem)
        assertEquals(2, api.goals.size)
    }

    @Test fun `the draft and its ticks are kept when Android stops the app`() {
        val handle = SavedStateHandle()
        val model = reviewing(handle = handle)
        model.setTodo(0, trip.todos[0].copy(kept = false))
        val restored = model(handle.afterProcessDeath()).state.value
        assertEquals(model.state.value.plan, restored.plan)
        assertEquals("Phu Quoc in 4 days", restored.goal)
    }
}
