package com.scamchickenwings.todoapp.server.ai

import com.fasterxml.jackson.annotation.JsonFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** What the user wants to plan. [today] is the phone's own date, so "in 4 days" becomes the right day. */
data class PlanGoal(val goal: String, val today: LocalDate, val zone: ZoneId, val language: String)

enum class PlanPriority { low, medium, high }

/** What the app gets: checked by [PlanChecker], and nothing has been created from it. */
data class PlanDraft(
    /** Null when there are only habits, which have no category. */
    val category: PlanCategory?,
    val assumptions: List<String>,
    val todos: List<PlanTodo>,
    val habits: List<PlanHabit>,
)

data class PlanCategory(val name: String, val icon: String)

data class PlanTodo(
    val title: String,
    val description: String?,
    val dueDate: LocalDate?,
    @field:JsonFormat(pattern = "HH:mm") val dueTime: LocalTime?,
    val priority: PlanPriority,
)

data class PlanHabit(
    val name: String,
    val description: String?,
    val icon: String,
    /** 1 is Monday, 7 is Sunday. */
    val weekdays: List<Int>,
    val timesPerDay: Int,
)

/** The AI's answer as it came. Dates and times are text here, because the AI can write anything in them. */
data class RawPlan(
    val refused: Boolean = false,
    val question: String? = null,
    val category: RawCategory? = null,
    val assumptions: List<String> = emptyList(),
    val todos: List<RawTodo> = emptyList(),
    val habits: List<RawHabit> = emptyList(),
)

data class RawCategory(val name: String = "", val icon: String = "")

data class RawTodo(
    val title: String = "",
    val description: String? = null,
    val dueDate: String? = null,
    val dueTime: String? = null,
    val priority: String? = null,
)

data class RawHabit(
    val name: String = "",
    val description: String? = null,
    val icon: String = "",
    val weekdays: List<Int> = emptyList(),
    val timesPerDay: Int = 1,
)

/** Why there is no draft. [code] is what the app reads, so it must not change. */
enum class PlanError(val code: String, val status: Int) {
    INVALID_REQUEST("invalid_request", 400),
    GOAL_TOO_VAGUE("goal_too_vague", 422),
    GOAL_REFUSED("goal_refused", 422),
    DAILY_LIMIT("daily_limit", 429),
    AI_UNAVAILABLE("ai_unavailable", 503),
}

/** [question] goes with [PlanError.GOAL_TOO_VAGUE]: what the AI would like to know. */
class PlanException(val error: PlanError, val question: String? = null, cause: Throwable? = null) :
    RuntimeException(error.code, cause)
