package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.DayOfWeek
import java.time.LocalDate

// December 2026: Monday is the 7th and the 14th.
internal fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)

internal val MON_WED_FRI = DaysMask.of(listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))

internal fun schedule(from: LocalDate, mask: Int = DaysMask.EVERY_DAY, target: Int = 1, habitId: Long = 1) =
    HabitSchedule(habitId, from, mask, target)

internal fun done(date: LocalDate, count: Int = 1, habitId: Long = 1) =
    HabitLog(habitId, date, HabitLogStatus.DONE, count, note = null, loggedAt = 0)

internal fun skipped(date: LocalDate, habitId: Long = 1) =
    HabitLog(habitId, date, HabitLogStatus.SKIPPED, count = 0, note = null, loggedAt = 0)

/** A habit that starts on the first schedule's effectiveFrom, as the repository keeps it. */
internal fun history(schedules: List<HabitSchedule>, vararg logs: HabitLog) =
    HabitHistory(schedules.minOf { it.effectiveFrom }, schedules, logs.toList())
