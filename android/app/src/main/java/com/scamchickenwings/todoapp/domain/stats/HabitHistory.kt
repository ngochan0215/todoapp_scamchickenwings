package com.scamchickenwings.todoapp.domain.stats

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import java.time.LocalDate

/** How one day went for a habit, judged by the schedule in effect that day. */
enum class DayResult {
    /** Before the start date, or not one of that day's scheduled days. A log on it does not count. */
    UNSCHEDULED,

    /** Checked in at least the target count of that day's schedule. */
    COMPLETED,

    /** Skipped: neither breaks nor adds to a streak, and leaves the weekly rate's denominator. */
    SKIPPED,

    /** Scheduled, but no log or fewer check-ins than the target: missed, or still open if it is today. */
    NOT_COMPLETED,
}

/** One habit's start date, schedule history and logs, read day by day (section 4). */
class HabitHistory(
    val startDate: LocalDate,
    schedules: List<HabitSchedule>,
    logs: List<HabitLog>,
) {
    private val resolver = ScheduleResolver(schedules)
    private val logsByDate = logs.associateBy { it.date }

    fun resultOn(date: LocalDate): DayResult {
        if (date < startDate) return DayResult.UNSCHEDULED
        val schedule = resolver.on(date) ?: return DayResult.UNSCHEDULED
        if (!resolver.isScheduled(date)) return DayResult.UNSCHEDULED
        val log = logsByDate[date] ?: return DayResult.NOT_COMPLETED
        return when (log.status) {
            HabitLogStatus.SKIPPED -> DayResult.SKIPPED
            HabitLogStatus.DONE ->
                if (log.count >= schedule.targetCount) DayResult.COMPLETED else DayResult.NOT_COMPLETED
        }
    }

    companion object {
        /** [schedules] and [logs] may hold other habits' rows; only [habit]'s are kept. */
        fun of(habit: Habit, schedules: List<HabitSchedule>, logs: List<HabitLog>) = HabitHistory(
            startDate = habit.startDate,
            schedules = schedules.filter { it.habitId == habit.id },
            logs = logs.filter { it.habitId == habit.id },
        )
    }
}
