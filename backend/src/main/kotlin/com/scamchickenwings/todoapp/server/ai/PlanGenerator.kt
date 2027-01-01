package com.scamchickenwings.todoapp.server.ai

/** Drafts a plan. Throws [PlanException] when there is none to give. app.ai.provider picks which one runs. */
fun interface PlanGenerator {
    fun generate(goal: PlanGoal): RawPlan
}
