package com.scamchickenwings.todoapp.domain.model

import java.time.LocalDate
import java.time.LocalTime

/** [daysMask] and [targetCount] are the current schedule; past days must use the schedule history instead. */
data class Habit(
    val id: Long,
    val name: String,
    val description: String?,
    val icon: String,
    val color: String,
    val daysMask: Int,
    val startDate: LocalDate,
    val targetCount: Int,
    val isArchived: Boolean,
    /** Last change, epoch ms. For an archived habit this is when it was archived (S09). */
    val updatedAt: Long = 0,
    /** G08: when it is done, on each of its days; null for any time. [endTime] only with a [startTime]. */
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
)
