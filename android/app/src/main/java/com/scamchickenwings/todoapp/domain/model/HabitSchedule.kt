package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate

/** One row of a habit's schedule history (section 2a): in effect from [effectiveFrom] until the next row starts. */
data class HabitSchedule(
    val habitId: Long,
    val effectiveFrom: LocalDate,
    val daysMask: Int,
    val targetCount: Int,
)
