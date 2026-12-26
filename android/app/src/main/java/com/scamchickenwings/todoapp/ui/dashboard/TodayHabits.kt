package com.scamchickenwings.todoapp.ui.dashboard

import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.ui.habit.isScheduled
import com.scamchickenwings.todoapp.ui.habit.isScheduledOn
import com.scamchickenwings.todoapp.ui.habit.scheduleOf
import java.time.LocalDate

// What the Today screen (S02) shows for habits: the sticker tiles (C02) and the week strip, whose
// today frame and headline are the day's progress (C04). Pure functions, unit-tested.

/** One habit sticker tile (Figma "Habit sticker tile"). Partial: checked in fewer times than its target (A16). */
enum class TileState { Due, Partial, Done, Skipped }

data class TodayHabit(
    val habit: Habit,
    val state: TileState,
    /** When today's check-in was logged (epoch ms), for "Done 07:40". */
    val doneAt: Long?,
    /** Today's check-ins, for "5 of 8". */
    val count: Int = 0,
)

/** One day of the header's week strip (Figma "Week frame"). */
enum class FrameState {
    /** At least one habit done that day. */
    Stuck,
    /** Habits were due and none was done. */
    Missed,
    /** A past day with nothing due. */
    Empty,
    Today,
    Future,
}

data class WeekFrameDay(
    val date: LocalDate,
    val state: FrameState,
    /** Colour (hex) of the first habit done that day; null when none was. */
    val stickerColor: String?,
    val done: Int,
    /** Habits due that day: scheduled or logged, minus the skipped ones. */
    val due: Int,
)

/** Totals for the header and the Habits section header. */
data class DayProgress(val done: Int, val left: Int) {
    val allDone: Boolean get() = left == 0 && done > 0
}

/**
 * Today's tiles in display order: every habit due today, plus any already logged today (a habit
 * can carry a log on a day its schedule has since dropped). Habits not due and not logged are left out.
 */
fun todayHabits(habits: List<Habit>, logs: List<HabitLog>, today: LocalDate): List<TodayHabit> {
    val byHabit = logs.filter { it.date == today }.associateBy { it.habitId }
    return habits.mapNotNull { habit ->
        val log = byHabit[habit.id]
        when {
            log?.status == HabitLogStatus.DONE && log.count >= habit.targetCount ->
                TodayHabit(habit, TileState.Done, log.loggedAt, log.count)
            log?.status == HabitLogStatus.DONE -> TodayHabit(habit, TileState.Partial, null, log.count)
            log?.status == HabitLogStatus.SKIPPED -> TodayHabit(habit, TileState.Skipped, null)
            isScheduled(habit, today) -> TodayHabit(habit, TileState.Due, null)
            else -> null
        }
    }
}

fun progressOf(tiles: List<TodayHabit>) =
    DayProgress(
        done = tiles.count { it.state == TileState.Done },
        left = tiles.count { it.state == TileState.Due || it.state == TileState.Partial },
    )

/** The seven frames of [week]. Each habit's days are judged by [schedules], its schedule history. */
fun weekFrames(
    habits: List<Habit>,
    logs: List<HabitLog>,
    week: List<LocalDate>,
    today: LocalDate,
    schedules: Map<Long, ScheduleResolver> = emptyMap(),
): List<WeekFrameDay> {
    val colours = habits.associate { it.id to it.color }
    val byId = habits.associateBy { it.id }
    return week.map { date ->
        val dayLogs = logs.filter { it.date == date && it.habitId in colours }
        val logged = dayLogs.associateBy { it.habitId }
        // Done only at that day's target (A16): a partial day is still due.
        val done = dayLogs.filter { log ->
            val habit = byId.getValue(log.habitId)
            val target = scheduleOf(habit, schedules).on(date)?.targetCount ?: habit.targetCount
            log.status == HabitLogStatus.DONE && log.count >= target
        }
        val due = habits.count { habit ->
            val log = logged[habit.id]
            if (log != null) log.status == HabitLogStatus.DONE else isScheduledOn(habit, scheduleOf(habit, schedules), date)
        }
        val state = when {
            date > today -> FrameState.Future
            date == today -> FrameState.Today
            done.isNotEmpty() -> FrameState.Stuck
            due > 0 -> FrameState.Missed
            else -> FrameState.Empty
        }
        val first = done.minByOrNull { it.loggedAt }
        WeekFrameDay(date, state, first?.let { colours[it.habitId] }, done.size, due)
    }
}
