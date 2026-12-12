package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.Embedded

/** Result of query C02: a habit due that day with its log for the day (null if not logged yet). */
data class HabitWithLog(
    @Embedded val habit: HabitEntity,
    @Embedded(prefix = "log_") val log: HabitLogEntity?,
)
