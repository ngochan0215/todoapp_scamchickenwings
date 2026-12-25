package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate

// one day check-in of a habit
data class HabitLog(
        val habitId: Long,
        val date: LocalDate,
        val status: HabitLogStatus,
        val count: Int,
        val note: String?,
        /** When it was logged, in epoch ms (S07 shows "Checked in today at 07:40"). */
        val loggedAt: Long,
)

enum class HabitLogStatus {
    DONE,
    SKIPPED
}
