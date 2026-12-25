package com.scamchickenwings.todoapp.ui.habit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import java.time.DayOfWeek
import java.time.LocalDate

/** One slot of the week row on a habit card (Figma "Week mark"). */
enum class WeekMarkState { Done, Skipped, Missed, Today, Scheduled, Off }

/**
 * The big stamp on the right of a habit card (Figma "Habit stamp"). Partial: checked in today, but
 * fewer times than the habit's target (A16), shown as "5/8".
 */
enum class StampState { Due, Partial, Done, Skipped, NotToday }

data class WeekDay(val date: LocalDate, val state: WeekMarkState)

/** The seven days of the week that holds [today], starting on [weekStart]. */
fun weekOf(today: LocalDate, weekStart: DayOfWeek): List<LocalDate> = WeeklyStats.weekOf(today, weekStart).days

/** The seven weekdays in order, from [weekStart]. */
fun weekdaysFrom(weekStart: DayOfWeek): List<DayOfWeek> = List(7) { weekStart.plus(it.toLong()) }

/**
 * Week marks for [habit]. [logs] are this habit's logs; others are ignored. Each day is judged by
 * [schedule], the habit's schedule history, so changing its days does not redraw earlier days.
 */
fun weekMarks(
    habit: Habit,
    logs: List<HabitLog>,
    week: List<LocalDate>,
    today: LocalDate,
    schedule: ScheduleResolver = currentSchedule(habit),
): List<WeekDay> {
    val byDate = logs.filter { it.habitId == habit.id }.associateBy { it.date }
    return week.map { date ->
        val log = byDate[date]
        val target = schedule.on(date)?.targetCount ?: habit.targetCount
        val state = when {
            // Fewer check-ins than that day's target (A16): still open today, missed before it.
            log?.status == HabitLogStatus.DONE && log.count >= target -> WeekMarkState.Done
            log?.status == HabitLogStatus.SKIPPED -> WeekMarkState.Skipped
            !isScheduledOn(habit, schedule, date) -> WeekMarkState.Off
            date == today -> WeekMarkState.Today
            date < today -> WeekMarkState.Missed
            else -> WeekMarkState.Scheduled
        }
        WeekDay(date, state)
    }
}

/** Today's stamp for [habit]: [todayLog] is its log for today, if any. */
fun stampState(habit: Habit, todayLog: HabitLog?, today: LocalDate): StampState = when {
    todayLog?.status == HabitLogStatus.DONE ->
        if (todayLog.count >= habit.targetCount) StampState.Done else StampState.Partial
    todayLog?.status == HabitLogStatus.SKIPPED -> StampState.Skipped
    isScheduled(habit, today) -> StampState.Due
    else -> StampState.NotToday
}

/**
 * [habit] is due on [date] by its current days. Right for today, whose schedule is always the current
 * one; past days use [isScheduledOn].
 */
fun isScheduled(habit: Habit, date: LocalDate): Boolean =
    date >= habit.startDate && DaysMask.contains(habit.daysMask, date.dayOfWeek)

/** [habit] was due on [date] by the schedule it had that day. */
fun isScheduledOn(habit: Habit, schedule: ScheduleResolver, date: LocalDate): Boolean =
    date >= habit.startDate && schedule.isScheduled(date)

/** [habit]'s history from [schedules], or only its current schedule when it has no rows there. */
fun scheduleOf(habit: Habit, schedules: Map<Long, ScheduleResolver>): ScheduleResolver =
    schedules[habit.id] ?: currentSchedule(habit)

/** The habit's current days as a one-row history: every past day judged by today's schedule. */
fun currentSchedule(habit: Habit) =
    ScheduleResolver(listOf(HabitSchedule(habit.id, habit.startDate, habit.daysMask, habit.targetCount)))
