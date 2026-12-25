package com.scamchickenwings.todoapp.ui.habit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One slot of the week row on a habit card (Figma "Week mark"). */
enum class WeekMarkState { Done, Skipped, Missed, Today, Scheduled, Off }

/** The big stamp on the right of a habit card (Figma "Habit stamp"). */
enum class StampState { Due, Done, Skipped, NotToday }

data class WeekDay(val date: LocalDate, val state: WeekMarkState)

/** The seven days of the week that holds [today], starting on [weekStart]. */
fun weekOf(today: LocalDate, weekStart: DayOfWeek): List<LocalDate> {
    val first = today.with(TemporalAdjusters.previousOrSame(weekStart))
    return List(7) { first.plusDays(it.toLong()) }
}

/**
 * Week marks for [habit]. [logs] are this habit's logs; others are ignored.
 *
 * Uses the habit's current days, not the schedule history, so a schedule changed mid-week also
 * redraws the days before the change. ScheduleResolver (step 2) will fix that.
 */
fun weekMarks(habit: Habit, logs: List<HabitLog>, week: List<LocalDate>, today: LocalDate): List<WeekDay> {
    val byDate = logs.filter { it.habitId == habit.id }.associateBy { it.date }
    return week.map { date ->
        val log = byDate[date]
        val state = when {
            log?.status == HabitLogStatus.DONE -> WeekMarkState.Done
            log?.status == HabitLogStatus.SKIPPED -> WeekMarkState.Skipped
            !isScheduled(habit, date) -> WeekMarkState.Off
            date == today -> WeekMarkState.Today
            date < today -> WeekMarkState.Missed
            else -> WeekMarkState.Scheduled
        }
        WeekDay(date, state)
    }
}

/** Today's stamp for [habit]: [todayLog] is its log for today, if any. */
fun stampState(habit: Habit, todayLog: HabitLog?, today: LocalDate): StampState = when {
    todayLog?.status == HabitLogStatus.DONE -> StampState.Done
    todayLog?.status == HabitLogStatus.SKIPPED -> StampState.Skipped
    isScheduled(habit, today) -> StampState.Due
    else -> StampState.NotToday
}

/** [habit] is due on [date] by its current days (see [weekMarks] on schedule history). */
fun isScheduled(habit: Habit, date: LocalDate): Boolean =
    date >= habit.startDate && DaysMask.contains(habit.daysMask, date.dayOfWeek)
