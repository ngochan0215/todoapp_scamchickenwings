package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate

// one day check-in of a habit
data class HabitLog(
        val habitId: Long,
        val date: LocalDate,
        val status: HabitLogStatus,
        val count: Int,
        val note: String?,
)

enum class HabitLogStatus {
    DONE,
    SKIPPED
}
