package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.data.local.entity.HabitBreakEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule

internal fun HabitEntity.toModel() = Habit(
    id = id,
    name = name,
    description = description,
    icon = icon,
    color = color,
    daysMask = daysMask,
    startDate = startDate,
    targetCount = targetCount,
    isArchived = isArchived,
    updatedAt = updatedAt,
    startTime = startTime,
    endTime = endTime,
)

internal fun HabitLogEntity.toModel() = HabitLog(
    habitId = habitId,
    date = logDate,
    status = if (status == HabitLogEntity.STATUS_SKIPPED) HabitLogStatus.SKIPPED else HabitLogStatus.DONE,
    count = count,
    note = note,
    loggedAt = loggedAt,
)

internal fun HabitBreakEntity.toModel() = HabitBreak(startDate, endDate)

internal fun HabitScheduleEntity.toModel() = HabitSchedule(
    habitId = habitId,
    effectiveFrom = effectiveFrom,
    daysMask = daysMask,
    targetCount = targetCount,
)
