package com.scamchickenwings.todoapp.domain.model

import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** G08. Today is Monday 14 December 2026. */
class HabitSeriesTest {
    private val today = LocalDate.of(2026, 12, 14)
    private val tueThu = DaysMask.of(listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
    private val habit = Habit(
        1, "Gym", null, "star", "#FF5C93", tueThu, LocalDate.of(2026, 12, 1), 1, isArchived = false,
        startTime = LocalTime.of(18, 0), endTime = LocalTime.of(19, 0),
    )
    private val running = HabitSeries("Gym", LocalDate.of(2026, 12, 1), null, tueThu, LocalTime.of(18, 0), LocalTime.of(19, 0))
    private val yesterday = today.minusDays(1)

    @Test fun `it starts on the habit's first day from today`() {
        assertEquals(LocalDate.of(2026, 12, 15), HabitSeries.of(habit, today)!!.start)
        assertEquals(LocalDate.of(2026, 12, 24), HabitSeries.of(habit.copy(startDate = LocalDate.of(2026, 12, 23)), today)!!.start)
        assertEquals(today, HabitSeries.of(habit.copy(daysMask = DaysMask.EVERY_DAY), today)!!.start)
    }

    @Test fun `no time or archived means no event`() {
        assertNull(HabitSeries.of(habit.copy(startTime = null, endTime = null), today))
        assertNull(HabitSeries.of(habit.copy(isArchived = true), today))
    }

    @Test fun `nothing changes, or only the name`() {
        assertEquals(SeriesPlan(running), HabitSeries.plan(running, habit, today))
        assertEquals(SeriesPlan(running.copy(title = "Swim")), HabitSeries.plan(running, habit.copy(name = "Swim"), today))
    }

    @Test fun `other days or times end it and start another`() {
        val ended = running.copy(until = yesterday)
        val everyDay = habit.copy(daysMask = DaysMask.EVERY_DAY)
        assertEquals(SeriesPlan(ended, HabitSeries.of(everyDay, today)), HabitSeries.plan(running, everyDay, today))
        val later = habit.copy(startTime = LocalTime.of(18, 30))
        assertEquals(SeriesPlan(ended, HabitSeries.of(later, today)), HabitSeries.plan(running, later, today))
        assertEquals(LocalTime.of(18, 30), HabitSeries.plan(running, later, today).next!!.time)
    }

    @Test fun `archived, deleted or without a time, it ends`() {
        val ended = SeriesPlan(running.copy(until = yesterday))
        assertEquals(ended, HabitSeries.plan(running, habit.copy(isArchived = true), today))
        assertEquals(ended, HabitSeries.plan(running, null, today))
        assertEquals(ended, HabitSeries.plan(running, habit.copy(startTime = null, endTime = null), today))
    }

    @Test fun `one that has not happened yet is replaced or removed`() {
        val ahead = running.copy(start = today.plusDays(1))
        val later = habit.copy(startTime = LocalTime.of(20, 0), endTime = null)
        assertEquals(SeriesPlan(HabitSeries.of(later, today)), HabitSeries.plan(ahead, later, today))
        assertEquals(SeriesPlan(), HabitSeries.plan(ahead, null, today))
    }

    @Test fun `days in a break are left out`() {
        val rest = listOf(HabitBreak(today, today.plusDays(9)))
        val event = running.toCalendarEvent(rest)
        assertEquals(listOf(15, 17, 22), event.repeat!!.except.map { it.dayOfMonth })
        assertEquals(listOf(15), running.copy(until = LocalDate.of(2026, 12, 16)).toCalendarEvent(rest).repeat!!.except.map { it.dayOfMonth })
    }
}
