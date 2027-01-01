package com.scamchickenwings.todoapp.server.ai

import org.springframework.stereotype.Service

/** H05: a draft for one goal. Creates nothing and keeps nothing but the day's count. */
@Service
class PlanService(private val generator: PlanGenerator, private val usage: AiUsage) {

    fun draft(caller: String, goal: PlanGoal): PlanDraft {
        val day = usage.take(caller)
        try {
            return PlanChecker.check(generator.generate(goal), goal.today)
        } catch (e: PlanException) {
            // Our problem, not the user's. A vague or refused goal did use the AI, so it counts.
            if (e.error == PlanError.AI_UNAVAILABLE) usage.giveBack(caller, day)
            throw e
        }
    }
}
