package com.scamchickenwings.todoapp.server.ai

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MockPlanGeneratorTest {
    private val today = LocalDate.of(2026, 12, 31)

    private fun draft(goal: String, language: String = "en") =
        PlanChecker.check(MockPlanGenerator().generate(PlanGoal(goal, today, ZoneId.of("Asia/Ho_Chi_Minh"), language)), today)

    @Test fun `a sample fits the rules, says it is one and follows the language`() {
        val vietnamese = draft("Đi Phú Quốc 4 ngày")
        assertEquals("Đi Phú Quốc 4 ngày", vietnamese.category?.name)
        assertEquals(listOf("Đây là bản nháp mẫu, chưa dùng AI."), vietnamese.assumptions)
        assertEquals(listOf(today, today.plusDays(1), today.plusDays(3)), vietnamese.todos.map { it.dueDate })
        assertEquals(1, vietnamese.habits.size)
        assertEquals(listOf("This is a sample draft, made without AI."), draft("Learn to swim").assumptions)
    }

    @Test fun `one word gets a question`() {
        assertEquals(PlanError.GOAL_TOO_VAGUE, assertFailsWith<PlanException> { draft("abc") }.error)
    }
}
