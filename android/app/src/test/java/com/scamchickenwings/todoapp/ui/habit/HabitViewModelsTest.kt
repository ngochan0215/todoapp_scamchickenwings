package com.scamchickenwings.todoapp.ui.habit

import androidx.lifecycle.SavedStateHandle
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.habit.archived.ArchivedEvent
import com.scamchickenwings.todoapp.ui.habit.archived.ArchivedHabitsViewModel
import com.scamchickenwings.todoapp.ui.habit.archived.ArchivedState
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailEvent
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailState
import com.scamchickenwings.todoapp.ui.habit.detail.HabitDetailViewModel
import com.scamchickenwings.todoapp.ui.habit.edit.HabitEditViewModel
import com.scamchickenwings.todoapp.ui.habit.list.HabitListEvent
import com.scamchickenwings.todoapp.ui.habit.list.HabitListState
import com.scamchickenwings.todoapp.ui.habit.list.HabitListViewModel
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S03, S07, S08 and S09 from tap to database and back. */
class HabitViewModelsTest : ViewModelTest() {
    private fun list() = HabitListViewModel(habits, settings, today, ticker)
    private fun detail(id: Long) = HabitDetailViewModel(args("habitId" to id), habits, reminders.repository, breaks, settings, today, ticker)
    private fun edit(id: Long?) = edit(args("habitId" to id))
    private fun edit(handle: SavedStateHandle) = HabitEditViewModel(handle, habits, reminders.repository, settings, today)

    // S03

    @Test fun `the list checks in, counts, and takes back`() {
        newHabit("Water", target = 2)
        val vm = list()
        val state = vm.state.watch()
        val events = vm.events.record()
        fun item() = state.loaded<HabitListState.Loaded>().items.single()

        vm.toggleStamp(item())
        assertEquals(HabitListEvent.CheckedIn(item().habit.id, "Water"), events.next())
        state.loaded<HabitListState.Loaded> { it.items.single().stamp == StampState.Partial }
        assertEquals(1, item().count)
        vm.toggleStamp(item())
        events.next()
        state.loaded<HabitListState.Loaded> { it.items.single().stamp == StampState.Done }
        vm.toggleStamp(item())
        assertEquals(HabitListEvent.Undone, events.next())
        state.loaded<HabitListState.Loaded> { it.items.single().stamp == StampState.Partial }
        vm.undoCheckIn(item().habit.id)
        state.loaded<HabitListState.Loaded> { it.items.single().stamp == StampState.Due }
    }

    @Test fun `a habit not on today cannot be stamped`() {
        newHabit("Sunday run", daysMask = 64)
        val vm = list()
        val item = vm.state.watch().loaded<HabitListState.Loaded>().items.single()
        assertEquals(StampState.NotToday, item.stamp)
        vm.toggleStamp(item)
        // A stale card that still says Due is refused by the repository.
        vm.toggleStamp(item.copy(stamp = StampState.Due))
        assertEquals(HabitListEvent.Failed(HabitError.NOT_SCHEDULED), vm.events.record().next())
    }

    @Test fun `the order is kept, and the list turns the page at midnight`() {
        val a = newHabit("A")
        val b = newHabit("B")
        val vm = list()
        val state = vm.state.watch()
        state.loaded<HabitListState.Loaded> { it.items.size == 2 }
        vm.reorder(listOf(b.id, a.id))
        state.loaded<HabitListState.Loaded> { list -> list.items.map { it.habit.name } == listOf("B", "A") }
        vm.toggleStamp(state.loaded<HabitListState.Loaded>().items.first())
        state.loaded<HabitListState.Loaded> { it.items.first().stamp == StampState.Done }
        moveTo(monday.plusDays(1).atTime(0, 0))
        val next = state.loaded<HabitListState.Loaded> { it.today == monday.plusDays(1) }
        assertEquals(StampState.Due, next.items.first().stamp)
    }

    @Test fun `a broken database shows Failed, and Try again reads it afresh`() {
        newHabit()
        breakTable("habit_schedules")
        val vm = list()
        val state = vm.state.watch()
        state.loaded<HabitListState.Failed>()
        repair("habit_schedules")
        vm.retry()
        assertEquals(1, state.loaded<HabitListState.Loaded>().items.size)
    }

    @Test fun `a check-in the database refuses is an event, not a crash`() {
        val habit = newHabit()
        val vm = list()
        val item = vm.state.watch().loaded<HabitListState.Loaded>().items.single()
        breakTable("habit_logs")
        vm.toggleStamp(item)
        assertEquals(HabitListEvent.Failed(null), vm.events.record().next())
        repair("habit_logs")
        assertTrue(await { habits.observeLogsOf(habit.id).first().isEmpty() })
    }

    // S07

    @Test fun `the detail screen checks in with a note, skips and undoes`() {
        val habit = newHabit(startDate = monday.minusDays(10))
        doneOn(habit, monday.minusDays(2), monday.minusDays(1))
        val vm = detail(habit.id)
        val state = vm.state.watch()
        assertEquals(2, state.loaded<HabitDetailState.Loaded>().currentStreak)

        vm.checkIn("Chapter 3")
        val done = state.loaded<HabitDetailState.Loaded> { it.stamp == StampState.Done }
        assertEquals("Chapter 3", done.todayNote)
        assertEquals(3, done.currentStreak)
        assertEquals(clock.millis(), done.checkedInAt)
        vm.undoCheckIn()
        state.loaded<HabitDetailState.Loaded> { it.stamp == StampState.Due }
        vm.skip("Sick")
        val skipped = state.loaded<HabitDetailState.Loaded> { it.stamp == StampState.Skipped }
        assertEquals("Sick", skipped.todayNote)
        assertEquals(2, skipped.currentStreak)
        assertNull(skipped.checkedInAt)
        assertEquals(0, skipped.todayCount)
    }

    @Test fun `a counted habit says so after each check-in, a plain one does not`() {
        val water = newHabit("Water", target = 3)
        val vm = detail(water.id)
        val events = vm.events.record()
        vm.state.watch().loaded<HabitDetailState.Loaded>()
        vm.checkIn()
        assertEquals(HabitDetailEvent.Counted, events.next())
        vm.checkIn("x".repeat(201))
        assertEquals(HabitDetailEvent.Failed(HabitError.NOTE_TOO_LONG), events.next())
    }

    @Test fun `the calendar goes back to the start month and no further than this one`() {
        val habit = newHabit(startDate = monday.minusMonths(1))
        val vm = detail(habit.id)
        val state = vm.state.watch()
        val now = state.loaded<HabitDetailState.Loaded>()
        assertTrue(now.canGoBack)
        assertFalse(now.canGoForward)
        vm.previousMonth()
        val before = state.loaded<HabitDetailState.Loaded> { it.month == YearMonth.of(2026, 11) }
        assertFalse(before.canGoBack)
        assertTrue(before.canGoForward)
        vm.nextMonth()
        state.loaded<HabitDetailState.Loaded> { it.month == YearMonth.of(2026, 12) }
    }

    @Test fun `archiving tells the screen, deleting closes it`() {
        val habit = newHabit()
        val vm = detail(habit.id)
        val state = vm.state.watch()
        val events = vm.events.record()
        state.loaded<HabitDetailState.Loaded>()
        vm.archive()
        assertEquals(HabitDetailEvent.Archived, events.next())
        vm.delete()
        state.loaded<HabitDetailState.Gone>()
        vm.checkIn()
        assertEquals(HabitDetailEvent.Failed(HabitError.NOT_FOUND), events.next())
    }

    @Test fun `the detail screen recovers from a broken database`() {
        val habit = newHabit()
        breakTable("habit_logs")
        val vm = detail(habit.id)
        val state = vm.state.watch()
        state.loaded<HabitDetailState.Failed>()
        vm.checkIn()
        assertEquals(HabitDetailEvent.Failed(null), vm.events.record().next())
        repair("habit_logs")
        vm.retry()
        state.loaded<HabitDetailState.Loaded>()
    }

    // S08

    @Test fun `a new habit shows its errors only after Save, then is saved with everything chosen`() {
        await { settings.setDefaultRemindTime(LocalTime.of(6, 30)); settings.setWeekStartDay(DayOfWeek.SUNDAY) }
        val vm = edit(null)
        val state = vm.state.watch()
        state.await { it.weekStart == DayOfWeek.SUNDAY }
        vm.save()
        assertEquals(setOf(HabitError.NAME_EMPTY), state.await { it.showErrors }.fieldErrors.values.toSet())

        vm.setName("  Đọc sách  ")
        vm.setDescription("20 trang")
        vm.setIcon(HabitIcon.Moon)
        vm.setColor(StickerColor.Teal)
        vm.setEveryDay(false)
        DayOfWeek.entries.forEach { if (vm.state.value.form.toDraft().daysMask and (1 shl it.value - 1) != 0) vm.toggleDay(it) }
        assertTrue(HabitError.NO_DAYS_SELECTED in vm.state.value.errors)
        vm.toggleDay(DayOfWeek.TUESDAY)
        vm.setTargetCount(500)
        assertEquals(99, vm.state.value.form.targetCount)
        vm.setTargetCount(0)
        assertEquals(1, vm.state.value.form.targetCount)
        vm.setReminderOn(true)
        assertEquals(LocalTime.of(6, 30), vm.state.value.form.reminder?.time)
        vm.setReminderTime(LocalTime.of(21, 0))
        vm.setStartDate(monday.minusDays(1))
        assertTrue(HabitError.START_DATE_IN_PAST in vm.state.value.errors)
        vm.setStartDate(monday)
        assertTrue(vm.state.value.dirty)
        vm.save()
        vm.save() // a double tap saves once
        state.await { it.saved }

        val saved = await { habits.observeHabits().first() }.single()
        assertEquals("Đọc sách", saved.name)
        assertEquals("20 trang", saved.description)
        assertEquals(2, saved.daysMask)
        assertEquals("#2EC4B6", saved.color)
        assertEquals(HabitReminder(LocalTime.of(21, 0)), await { reminders.repository.observeForHabit(saved.id).first() })
    }

    @Test fun `editing keeps the check-in and warns when the new days leave today out`() {
        val habit = newHabit()
        await { habits.checkIn(habit.id, monday) }
        val vm = edit(habit.id)
        val state = vm.state.watch()
        state.await { !it.loading }
        assertFalse(vm.state.value.dirty)
        assertFalse(vm.state.value.warnTodayUnscheduled)
        vm.setEveryDay(false)
        vm.toggleDay(DayOfWeek.TUESDAY)
        assertTrue(vm.state.value.warnTodayUnscheduled)
        // Moving the start past the check-in is only found by the repository.
        vm.setStartDate(monday.plusDays(1))
        vm.save()
        assertTrue(HabitError.START_DATE_AFTER_CHECK_IN in state.await { it.saveErrors.isNotEmpty() }.errors)
        assertFalse(vm.state.value.saving)
        vm.setStartDate(monday)
        assertTrue(vm.state.value.errors.isEmpty())
        vm.save()
        state.await { it.saved }
    }

    @Test fun `a habit deleted before or during editing closes the form`() {
        assertTrue(edit(42).state.watch().await { !it.loading }.notFound)
        val habit = newHabit()
        val vm = edit(habit.id)
        val state = vm.state.watch()
        state.await { !it.loading }
        await { habits.delete(habit.id) }
        vm.setName("New name")
        vm.save()
        assertTrue(state.await { it.notFound }.saveErrors.isEmpty())
    }

    @Test fun `a form that cannot be read or saved keeps what was typed`() {
        val habit = newHabit()
        breakTable("habits")
        val vm = edit(habit.id)
        val state = vm.state.watch()
        state.await { it.loadFailed }
        vm.save() // nothing is loaded yet, so nothing may be written over the habit
        assertFalse(vm.state.value.saving)
        repair("habits")
        vm.retry()
        state.await { !it.loading && !it.loadFailed }
        vm.setName("Kept")
        breakTable("habits")
        vm.save()
        assertEquals("Kept", state.await { it.saveFailed }.form.name)
        repair("habits")
        vm.save()
        assertFalse(state.await { it.saved }.saveFailed)
    }

    @Test fun `a form comes back as typed after Android stopped the app, and starts no earlier than today`() {
        val handle = args("habitId" to null)
        val typed = edit(handle)
        typed.setName("Read")
        typed.setReminderOn(true)
        moveTo(monday.plusDays(1).atTime(8, 0))
        val restored = edit(handle.afterProcessDeath())
        assertEquals(typed.state.value.form.copy(startDate = monday.plusDays(1)), restored.state.value.form)
        val state = restored.state.watch()
        restored.save()
        state.await { it.saved }

        val saved = args("habitId" to await { habits.observeHabits().first() }.single().id)
        val editing = edit(saved)
        editing.state.watch().await { !it.loading }
        editing.setName("Write")
        val back = edit(saved.afterProcessDeath()).state.watch().await { !it.loading }
        assertEquals("Write" to "Read", back.form.name to back.initial.name)
    }

    @Test fun `a new habit left open past midnight still starts today`() {
        val vm = edit(null)
        val state = vm.state.watch()
        vm.setName("Read")
        moveTo(monday.plusDays(1).atTime(0, 5))
        vm.save()
        state.await { it.saved }
        assertEquals(monday.plusDays(1), await { habits.observeHabits().first() }.single().startDate)
    }

    @Test fun `a start date picked before midnight is refused after it, with today offered`() {
        val vm = edit(null)
        val state = vm.state.watch()
        vm.setName("Read")
        vm.setStartDate(monday.plusDays(1))
        moveTo(monday.plusDays(2).atTime(0, 5))
        vm.save()
        assertEquals(HabitError.START_DATE_IN_PAST, state.await { it.showErrors }.fieldErrors.values.single())
        assertEquals(monday.plusDays(2), vm.state.value.earliestStart)
    }

    // S09

    @Test fun `archived habits can be restored or deleted`() {
        val a = newHabit("A")
        val b = newHabit("B")
        await { habits.archive(a.id); habits.archive(b.id) }
        val vm = ArchivedHabitsViewModel(habits)
        val state = vm.state.watch()
        val events = vm.events.record()
        assertEquals(2, state.loaded<ArchivedState.Loaded>().habits.size)
        vm.restore(a)
        assertEquals(ArchivedEvent.Restored("A"), events.next())
        vm.delete(b)
        state.loaded<ArchivedState.Loaded> { it.habits.isEmpty() }
        vm.restore(b)
        assertEquals(ArchivedEvent.Failed, events.next())
        breakTable("habits")
        vm.delete(a)
        assertEquals(ArchivedEvent.Failed, events.next())
        vm.retry()
        state.loaded<ArchivedState.Failed>()
        repair("habits")
        vm.retry()
        state.loaded<ArchivedState.Loaded>()
    }
}
