package com.scamchickenwings.todoapp.ui.habit.edit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitEditStateTest {
    // Thursday
    private val today = LocalDate.of(2026, 12, 10)

    private fun state(form: HabitForm = HabitForm(name = "Read", startDate = today), showErrors: Boolean = true) =
        HabitEditState(isNew = true, today = today, loading = false, form = form, initial = form, showErrors = showErrors)

    @Test
    fun `errors stay hidden until the first save`() {
        val blank = HabitForm(startDate = today)
        assertEquals(emptyMap<FormField, HabitError>(), state(blank, showErrors = false).fieldErrors)
        assertEquals(mapOf(FormField.Name to HabitError.NAME_EMPTY), state(blank).fieldErrors)
    }

    @Test
    fun `chosen days with none picked is an error on the days field`() {
        val form = HabitForm(name = "Read", everyDay = false, startDate = today)
        assertEquals(HabitError.NO_DAYS_SELECTED, state(form).fieldErrors[FormField.Days])
        val picked = form.toggleDay(MONDAY).toggleDay(WEDNESDAY)
        assertEquals(DaysMask.of(listOf(MONDAY, WEDNESDAY)), picked.daysMask)
        assertTrue(state(picked).fieldErrors.isEmpty())
    }

    @Test
    fun `every day keeps the chosen days for later`() {
        val form = HabitForm(name = "Read", everyDay = false, startDate = today).toggleDay(MONDAY)
        val everyDay = form.copy(everyDay = true)
        assertEquals(DaysMask.EVERY_DAY, everyDay.daysMask)
        assertEquals(DaysMask.of(listOf(MONDAY)), everyDay.copy(everyDay = false).daysMask)
    }

    @Test
    fun `a saved habit may keep its past start date`() {
        val past = today.minusDays(30)
        val form = HabitForm(name = "Read", startDate = past)
        assertEquals(HabitError.START_DATE_IN_PAST, state(form).fieldErrors[FormField.StartDate])
        val editing = state(form).copy(isNew = false, savedStartDate = past)
        assertTrue(editing.fieldErrors.isEmpty())
        assertEquals(past, editing.earliestStart)
    }

    @Test
    fun `a form round-trips a habit and notices changes`() {
        val habit = Habit(1, "Read", null, "book-open", StickerColor.Sky.hex, DaysMask.of(listOf(MONDAY)), today, 1, false)
        val form = HabitForm.from(habit)
        assertEquals(HabitIcon.Book, form.icon)
        assertEquals(StickerColor.Sky, form.color)
        assertFalse(form.everyDay)
        assertEquals(habit.daysMask, form.toDraft().daysMask)
        val editing = state(form)
        assertFalse(editing.dirty)
        assertTrue(editing.copy(form = form.copy(name = "Read more")).dirty)
    }

    @Test
    fun `warns when today is checked in but no longer scheduled`() {
        val checkedIn = state().copy(todayCheckedIn = true)
        assertFalse(checkedIn.warnTodayUnscheduled)
        val withoutToday = HabitForm(name = "Read", everyDay = false, startDate = today).toggleDay(MONDAY)
        assertTrue(checkedIn.copy(form = withoutToday).warnTodayUnscheduled)
        assertFalse(checkedIn.copy(form = withoutToday.toggleDay(THURSDAY)).warnTodayUnscheduled)
    }
}
