package com.scamchickenwings.todoapp.server.ai

import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

/**
 * Stands in for the AI, so the whole flow can be tried without a key. The draft is always the same sample
 * around the goal, and says so. A goal of one word gets a question, to show that state too.
 */
@Component
@ConditionalOnProperty("app.ai.provider", havingValue = "mock", matchIfMissing = true)
class MockPlanGenerator : PlanGenerator {
    init {
        LoggerFactory.getLogger(javaClass).warn("The AI planner gives sample plans. Set AI_PROVIDER=groq for real ones")
    }

    override fun generate(goal: PlanGoal): RawPlan {
        val vietnamese = goal.language.startsWith("vi") || goal.goal.any { it in VIETNAMESE }
        fun say(vi: String, en: String) = if (vietnamese) vi else en
        fun day(days: Long) = goal.today.plusDays(days).toString()

        if (goal.goal.none { it.isWhitespace() }) {
            return RawPlan(question = say("Bạn muốn làm gì, và khi nào?", "What do you want to get done, and by when?"))
        }
        return RawPlan(
            category = RawCategory(goal.goal, "list-checks"),
            assumptions = listOf(say("Đây là bản nháp mẫu, chưa dùng AI.", "This is a sample draft, made without AI.")),
            todos = listOf(
                RawTodo(say("Ghi ra những việc cần làm", "Write down what has to be done"), goal.goal, day(0), null, "high"),
                RawTodo(say("Chuẩn bị đồ cần dùng", "Get what you need ready"), null, day(1), "19:00", "medium"),
                RawTodo(say("Xem lại lần cuối", "Check everything once more"), null, day(3), null, "low"),
            ),
            habits = listOf(
                RawHabit(say("Dành 15 phút cho mục tiêu", "Spend 15 minutes on the goal"), null, "clock", (1..7).toList(), 1),
            ),
        )
    }

    private companion object {
        const val VIETNAMESE = "ăâđêôơưáàảãạắằẳẵặấầẩẫậéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ"
    }
}
