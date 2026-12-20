package com.scamchickenwings.todoapp.ui.dashboard

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus.DONE
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus.SKIPPED
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.ui.habit.weekOf
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayHabitsTest {
    // Thursday
    private val today = LocalDate.of(2026, 12, 10)
    private val week = weekOf(today, MONDAY)

    private fun habit(id: Long, color: String = "#FF5C93", mask: Int = DaysMask.EVERY_DAY, start: LocalDate = LocalDate.of(2026, 1, 1)) =
        Habit(id, "Habit $id", null, "book-open", color, mask, start, 1, false)

    private fun log(habitId: Long, date: LocalDate = today, status: HabitLogStatus = DONE, at: Long = 0) =
        HabitLog(habitId, date, status, 1, null, at)

    @Test
    fun `today shows due, done and skipped habits in display order`() {
        val habits = listOf(habit(1), habit(2), habit(3))
        val tiles = todayHabits(habits, listOf(log(2, at = 42), log(3, status = SKIPPED)), today)
        assertEquals(listOf(TileState.Due, TileState.Done, TileState.Skipped), tiles.map { it.state })
        assertEquals(42L, tiles[1].doneAt)
        assertNull(tiles[0].doneAt)
    }

    @Test
    fun `habits not on today, or not started yet, are left out`() {
        val notThursday = DaysMask.of(listOf(MONDAY))
        val habits = listOf(habit(1, mask = notThursday), habit(2, start = today.plusDays(1)), habit(3))
        assertEquals(listOf(3L), todayHabits(habits, emptyList(), today).map { it.habit.id })
    }

    @Test
    fun `a habit logged today stays even if its schedule no longer has today`() {
        val habits = listOf(habit(1, mask = DaysMask.of(listOf(MONDAY))))
        assertEquals(TileState.Done, todayHabits(habits, listOf(log(1)), today).single().state)
    }

    @Test
    fun `progress counts done and still due, skipped is neither`() {
        val tiles = todayHabits(listOf(habit(1), habit(2), habit(3)), listOf(log(1), log(3, status = SKIPPED)), today)
        val progress = progressOf(tiles)
        assertEquals(DayProgress(done = 1, left = 1), progress)
        assertFalse(progress.allDone)
        assertTrue(progressOf(tiles.filter { it.state != TileState.Due }).allDone)
        assertFalse(DayProgress(0, 0).allDone)
    }

    @Test
    fun `week frames count done over due and keep the first sticker`() {
        val habits = listOf(habit(1, "#FF5C93"), habit(2, "#4DA8FF"), habit(3, "#C8F03C"))
        val logs = listOf(
            log(2, week[0], at = 100), log(1, week[0], at = 200), // Monday: sky first, 2 of 3
            log(3, week[1], SKIPPED), // Tuesday: none done, 2 still due
            log(1, today, at = 5),
        )
        val frames = weekFrames(habits, logs, week, today)
        assertEquals(
            listOf(
                FrameState.Stuck, FrameState.Missed, FrameState.Missed, FrameState.Today,
                FrameState.Future, FrameState.Future, FrameState.Future,
            ),
            frames.map { it.state },
        )
        assertEquals("#4DA8FF", frames[0].stickerColor)
        assertEquals(2 to 3, frames[0].done to frames[0].due)
        assertEquals(0 to 2, frames[1].done to frames[1].due)
        assertEquals(1 to 3, frames[3].done to frames[3].due)
        assertEquals("#FF5C93", frames[3].stickerColor)
    }

    @Test
    fun `past days count the habits due by the schedule they had`() {
        // Only Thursdays until today, then every day: Monday had nothing due.
        val onlyThursday = DaysMask.of(listOf(THURSDAY))
        val history = mapOf(
            1L to ScheduleResolver(
                listOf(
                    HabitSchedule(1, LocalDate.of(2026, 1, 1), onlyThursday, 1),
                    HabitSchedule(1, today, DaysMask.EVERY_DAY, 1),
                ),
            ),
        )
        val frames = weekFrames(listOf(habit(1)), emptyList(), week, today, history)
        assertEquals(FrameState.Empty, frames[0].state)
        assertEquals(0 to 1, frames[3].done to frames[3].due)
    }

    @Test
    fun `a past day with nothing due is empty, and logs of deleted habits are ignored`() {
        val onlyThursday = DaysMask.of(listOf(THURSDAY))
        val frames = weekFrames(listOf(habit(1, mask = onlyThursday)), listOf(log(9, week[0])), week, today)
        assertEquals(FrameState.Empty, frames[0].state)
        assertEquals(0 to 0, frames[0].done to frames[0].due)
        assertNull(frames[0].stickerColor)
    }

    @Test
    fun `a habit below its target is partial and still left today`() {
        val water = Habit(1, "Water", null, "droplets", "#3FA9F5", DaysMask.EVERY_DAY, LocalDate.of(2026, 1, 1), 8, false)
        val partial = todayHabits(listOf(water), listOf(HabitLog(1, today, DONE, 5, null, 0)), today).single()
        assertEquals(TileState.Partial, partial.state)
        assertEquals(5, partial.count)
        assertEquals(DayProgress(done = 0, left = 1), progressOf(listOf(partial)))

        val full = todayHabits(listOf(water), listOf(HabitLog(1, today, DONE, 8, null, 0)), today).single()
        assertEquals(TileState.Done, full.state)
    }

    @Test
    fun `a week frame counts a habit only once it reaches that day's target`() {
        val water = Habit(1, "Water", null, "droplets", "#3FA9F5", DaysMask.EVERY_DAY, LocalDate.of(2026, 1, 1), 8, false)
        val monday = week.first()
        val frames = weekFrames(
            listOf(water),
            listOf(HabitLog(1, monday, DONE, 5, null, 0), HabitLog(1, monday.plusDays(1), DONE, 8, null, 0)),
            week,
            today,
        )
        assertEquals(FrameState.Missed, frames[0].state)
        assertEquals(0, frames[0].done)
        assertEquals(FrameState.Stuck, frames[1].state)
    }
}
