package com.scamchickenwings.todoapp.domain.model

import java.io.Serializable
import java.time.LocalDate
import java.time.LocalTime

/**
 * H01, H06: what the AI suggests for a goal. Only a draft: nothing in it exists until the user adds it
 * (H03). Serializable, so the draft is still there after Android stops the app in the background.
 */
data class Plan(
    /** Empty for no category. */
    val categoryName: String,
    val categoryIcon: String,
    /** What the AI had to guess, in its own words. */
    val assumptions: List<String>,
    val todos: List<PlannedTodo>,
    val habits: List<PlannedHabit>,
) : Serializable {
    val keptTodos: List<PlannedTodo> get() = todos.filter { it.kept }
    val keptHabits: List<PlannedHabit> get() = habits.filter { it.kept }
    val keptCount: Int get() = keptTodos.size + keptHabits.size
}

/** [kept] is its tick: only ticked items are added. */
data class PlannedTodo(
    val title: String,
    val description: String = "",
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val priority: TodoPriority = TodoPriority.MEDIUM,
    val kept: Boolean = true,
) : Serializable {
    fun toDraft(categoryId: Long? = null) = TodoDraft(
        title = title,
        description = description,
        priority = priority,
        dueDate = dueDate,
        dueTime = dueTime,
        categoryId = categoryId,
    )
}

data class PlannedHabit(
    val name: String,
    val description: String = "",
    val icon: String,
    /** One of the app's sticker colours; the AI does not choose it. */
    val color: String,
    val daysMask: Int,
    val targetCount: Int = 1,
    val kept: Boolean = true,
) : Serializable {
    /** Habits of a plan start on the day they are added. */
    fun toDraft(today: LocalDate) = HabitDraft(
        name = name,
        description = description,
        icon = icon,
        color = color,
        daysMask = daysMask,
        startDate = today,
        targetCount = targetCount,
    )
}

/** Why there is no draft. */
enum class PlanProblem { OFFLINE, UNAVAILABLE, DAILY_LIMIT, GOAL_TOO_VAGUE, GOAL_REFUSED }

/** [question] comes with [PlanProblem.GOAL_TOO_VAGUE]: what the AI would like to know. */
class PlanException(val problem: PlanProblem, val question: String? = null, cause: Throwable? = null) :
    Exception("No plan: $problem", cause)

/** What adding a plan made, so one Undo can take all of it away. */
data class AddedPlan(
    /** Null without todos, or when the user left the name empty. */
    val categoryId: Long?,
    val categoryName: String,
    /** False when the todos went into a category that was already there; Undo leaves that one alone. */
    val categoryIsNew: Boolean,
    val todoIds: List<Long>,
    val habitIds: List<Long>,
) : Serializable

/** The longest goal the server takes. */
const val MAX_GOAL_LENGTH = 500
