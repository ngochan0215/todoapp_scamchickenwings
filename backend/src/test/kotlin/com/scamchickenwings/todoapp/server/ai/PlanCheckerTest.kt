package com.scamchickenwings.todoapp.server.ai

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class PlanCheckerTest {
    private val today = LocalDate.of(2026, 12, 31)

    private fun check(vararg todos: RawTodo, habits: List<RawHabit> = emptyList(), category: String = "Trip") =
        PlanChecker.check(RawPlan(category = RawCategory(category, "star"), todos = todos.toList(), habits = habits), today)

    @Test fun `a good plan stays as it is`() {
        val plan = check(
            RawTodo("Đặt vé máy bay", "Hãng nào cũng được", "2027-01-02", "09:30", "high"),
            habits = listOf(RawHabit("Uống nước", "", "droplets", listOf(1, 2, 3, 4, 5, 6, 7), 8)),
        )
        assertEquals(PlanCategory("Trip", "star"), plan.category)
        assertEquals(
            PlanTodo("Đặt vé máy bay", "Hãng nào cũng được", LocalDate.of(2027, 1, 2), LocalTime.of(9, 30), PlanPriority.high),
            plan.todos.single(),
        )
        assertEquals(PlanHabit("Uống nước", null, "droplets", listOf(1, 2, 3, 4, 5, 6, 7), 8), plan.habits.single())
    }

    @Test fun `a past, far or unreadable date is taken away with its time`() {
        for (date in listOf("2026-12-30", "2099-01-01", "2027-02-30", "tomorrow", "")) {
            val todo = check(RawTodo("Pack", dueDate = date, dueTime = "09:00")).todos.single()
            assertNull(todo.dueDate, date)
            assertNull(todo.dueTime, date)
        }
        assertEquals(today, check(RawTodo("Pack", dueDate = "2026-12-31", dueTime = "25:00")).todos.single().dueDate)
    }

    @Test fun `long texts are cut after a word`() {
        val plan = check(
            RawTodo("word ".repeat(40)),
            habits = listOf(RawHabit("x".repeat(60), weekdays = listOf(1))),
            category = "name ".repeat(20),
        )
        assertTrue(plan.todos.single().title.length <= 100)
        assertTrue(plan.todos.single().title.endsWith("word…"))
        assertEquals("x".repeat(49) + "…", plan.habits.single().name)
        assertTrue(plan.category!!.name.length <= 50)
    }

    @Test fun `an item without a title or a weekday is dropped, and so is the same one twice`() {
        val plan = check(
            RawTodo("Pack"), RawTodo(" \n "), RawTodo("pack"),
            habits = listOf(RawHabit("Read"), RawHabit("Run", weekdays = listOf(0, 8)), RawHabit("Swim", weekdays = listOf(7, 1, 7, 9))),
        )
        assertEquals(listOf("Pack"), plan.todos.map { it.title })
        assertEquals(listOf(1, 7), plan.habits.single().weekdays)
    }

    @Test fun `too many items and odd values are brought within the limits`() {
        val plan = PlanChecker.check(
            RawPlan(
                category = RawCategory("", "rocket"),
                assumptions = List(9) { "Guess $it" },
                todos = List(40) { RawTodo("Todo $it", priority = "urgent") },
                habits = List(40) { RawHabit("Habit $it", icon = "rocket", weekdays = listOf(1), timesPerDay = 1000 * (it - 1)) },
            ),
            today,
        )
        assertEquals(PlanChecker.MAX_TODOS, plan.todos.size)
        assertEquals(PlanChecker.MAX_HABITS, plan.habits.size)
        assertEquals(3, plan.assumptions.size)
        assertEquals(PlanCategory("Todo 0", "star"), plan.category)
        assertEquals(PlanPriority.medium, plan.todos.first().priority)
        assertEquals(listOf(1, 1, 99, 99, 99), plan.habits.map { it.timesPerDay })
    }

    @Test fun `only habits make no category`() {
        assertNull(check(habits = listOf(RawHabit("Sleep early", weekdays = listOf(1)))).category)
    }

    @Test fun `nothing usable is a vague goal when the AI asks, and otherwise a failure`() {
        val vague = assertFailsWith<PlanException> { PlanChecker.check(RawPlan(question = "What for?"), today) }
        assertEquals(PlanError.GOAL_TOO_VAGUE, vague.error)
        assertEquals("What for?", vague.question)
        assertEquals(PlanError.AI_UNAVAILABLE, assertFailsWith<PlanException> { PlanChecker.check(RawPlan(), today) }.error)
    }
}
