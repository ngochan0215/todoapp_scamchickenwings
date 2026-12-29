package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.LocalDate

/**
 * G03: [logs] with a skipped day for each habit day from [from] to [to] that falls in one of [breaks],
 * so streaks, rates, calendars and tiles all treat a break like a skip (A13) without knowing of it.
 * A habit done during a break still counts. So does one started today (A16); on an earlier day an
 * unfinished one becomes skipped instead of missed.
 */
fun withBreakDays(
    logs: List<HabitLog>,
    breaks: List<HabitBreak>,
    habits: List<Habit>,
    schedules: List<HabitSchedule>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
): List<HabitLog> {
    val days = breaks
        .flatMap { rest -> generateSequence(maxOf(rest.start, from)) { it.plusDays(1) }.takeWhile { it <= minOf(rest.end, to) } }
        .distinct()
    if (days.isEmpty()) return logs
    val byHabit = ScheduleResolver.byHabit(schedules)
    val saved = logs.associateBy { it.habitId to it.date }
    val added = habits.flatMap { habit ->
        val schedule = byHabit[habit.id] ?: return@flatMap emptyList()
        days.filter { day ->
            val log = saved[habit.id to day]
            val open = log == null ||
                (day < today && log.status == HabitLogStatus.DONE && log.count < (schedule.on(day)?.targetCount ?: 1))
            open && day >= habit.startDate && schedule.isScheduled(day)
        }.map { HabitLog(habit.id, it, HabitLogStatus.SKIPPED, 0, saved[habit.id to it]?.note, 0, onBreak = true) }
    }
    if (added.isEmpty()) return logs
    val replaced = added.mapTo(HashSet()) { it.habitId to it.date }
    return logs.filterNot { (it.habitId to it.date) in replaced } + added
}
