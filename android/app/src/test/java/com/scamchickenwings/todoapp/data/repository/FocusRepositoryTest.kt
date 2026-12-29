package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.FocusTarget
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G04: the timer's rules, over a real database. */
class FocusRepositoryTest : ViewModelTest() {
    private fun Habit.target() = FocusTarget(FocusTarget.Kind.HABIT, id, name)
    private fun session() = await { focus.repository.session.first() }
    private fun count(habit: Habit) = await { habits.observeLogsOn(clock.now.toLocalDate()).first() }.firstOrNull { it.habitId == habit.id }?.count ?: 0
    private fun pass(minutes: Long) {
        clock.now = clock.now.plusMinutes(minutes)
    }

    @Test fun `a finished session counts once, however often it is looked at`() {
        val water = newHabit("Water", target = 8)
        await { focus.repository.start(water.target(), 25) }
        assertEquals(clock.millis() + 25 * 60_000, focus.alarmAt)
        pass(24)
        await { focus.repository.refresh() }
        assertEquals(FocusPhase.FOCUS, session()!!.phase)
        pass(1)
        repeat(3) { await { focus.repository.refresh() } }
        assertEquals(1, count(water))
        assertEquals(FocusPhase.FOCUS_OVER, session()!!.phase)
        assertEquals(1 to 8, session()!!.let { it.count to it.targetCount })
        assertEquals(1, focus.shown.size)
        assertNull(focus.alarmAt)
    }

    @Test fun `a habit done once a day is left to the user`() {
        val read = newHabit("Read")
        await { focus.repository.start(read.target(), 15) }
        pass(15)
        await { focus.repository.refresh() }
        assertEquals(0, count(read))
        assertNull(session()!!.count)
    }

    @Test fun `pausing keeps the time left, and stopping counts nothing`() {
        val water = newHabit("Water", target = 8)
        await { focus.repository.start(water.target(), 25) }
        pass(10)
        await { focus.repository.pause() }
        assertNull(focus.alarmAt)
        pass(60)
        await { focus.repository.refresh() }
        assertTrue(session()!!.isPaused)
        await { focus.repository.resume() }
        assertEquals(clock.millis() + 15 * 60_000, focus.alarmAt)
        await { focus.repository.clear() }
        assertNull(session())
        assertNull(focus.alarmAt)
        assertEquals(0, count(water))
    }

    @Test fun `a break follows, then another session`() {
        val water = newHabit("Water", target = 8)
        await { focus.repository.start(water.target(), 50) }
        pass(50)
        await { focus.repository.refresh() }
        await { focus.repository.startBreak() }
        assertFalse(focus.visible)
        assertEquals(clock.millis() + 10 * 60_000, focus.alarmAt)
        pass(10)
        await { focus.repository.refresh() }
        assertEquals(FocusPhase.BREAK_OVER, session()!!.phase)
        assertEquals("a break is not a session", 1, count(water))
        await { focus.repository.startAgain() }
        assertEquals(FocusPhase.FOCUS to 50, session()!!.let { it.phase to it.minutes })
    }

    @Test fun `noticed only the next day, or for a deleted habit, it counts nothing`() {
        val water = newHabit("Water", target = 8)
        await { focus.repository.start(water.target(), 25) }
        clock.now = clock.now.plusDays(1)
        await { focus.repository.refresh() }
        assertEquals(FocusPhase.FOCUS_OVER, session()!!.phase)
        assertEquals(0, count(water))
        await { focus.repository.startAgain() }
        await { habits.delete(water.id) }
        pass(25)
        await { focus.repository.refresh() }
        assertNull(session()!!.count)
    }
}
