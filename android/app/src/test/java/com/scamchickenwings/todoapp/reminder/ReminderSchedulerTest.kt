package com.scamchickenwings.todoapp.reminder

import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Alarms and notifications through the real repositories, as the screens use them. */
@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val tuesday = monday.plusDays(1)
    private val seven = LocalTime.of(7, 0)

    private var now: LocalDateTime = monday.atTime(6, 0)
    private var zoneId: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now.atZone(zoneId).toInstant()
    }

    private lateinit var db: AppDatabase
    private lateinit var fake: FakeReminders
    private lateinit var habits: HabitRepository
    private lateinit var todos: TodoRepository
    private lateinit var settings: SettingsRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        fake = FakeReminders(db, clock)
        habits = HabitRepository(db, TodayProvider(clock), clock, fake.repository, FakeCalendarSyncScheduler())
        todos = TodoRepository(db, clock, fake.repository, FakeCalendarSyncScheduler())
        settings = SettingsRepository(fake.settings, fake.scheduler)
    }

    @After fun tearDown() = db.close()

    // Habits (D01, D07, D12, D16)

    @Test fun `a new habit gets its alarm`() = runBlocking {
        val id = habits.create(habit())
        assertEquals(monday.atTime(seven), alarm())
        assertEquals(HabitReminder(seven), fake.repository.observeForHabit(id).first())
    }

    @Test fun `a habit without a reminder gets none`() = runBlocking {
        habits.create(habit(reminder = null))
        assertTrue(fake.alarms.isEmpty())
    }

    @Test fun `the alarm shows the reminder and sets the next day`() = runBlocking {
        val id = habits.create(habit())
        fire()
        assertEquals(listOf(NoticeTarget.Habit(id, monday, 0, 1)), fake.shown.map { it.target })
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `the same alarm twice shows it once`() = runBlocking {
        habits.create(habit())
        fire()
        fake.scheduler.onAlarm(reminderId())
        fake.scheduler.refreshAll()
        assertEquals(1, fake.shown.size)
    }

    @Test fun `checked in before the time means no reminder today`() = runBlocking {
        val id = habits.create(habit())
        habits.checkIn(id, monday)
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `undoing the check-in brings today's reminder back`() = runBlocking {
        val id = habits.create(habit())
        habits.checkIn(id, monday)
        habits.undoCheckIn(id, monday)
        assertEquals(monday.atTime(seven), alarm())
    }

    @Test fun `skipping today counts as handled`() = runBlocking {
        val id = habits.create(habit())
        habits.skip(id, monday)
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `a counted habit is handled only at its target`() = runBlocking {
        val id = habits.create(habit(targetCount = 2))
        habits.checkIn(id, monday)
        assertEquals(monday.atTime(seven), alarm())
        fire()
        assertEquals(NoticeTarget.Habit(id, monday, 1, 2), fake.shown.single().target)
        habits.checkIn(id, monday)
        assertTrue(fake.visible.isEmpty())
    }

    @Test fun `checking in takes the notification away`() = runBlocking {
        val id = habits.create(habit())
        fire()
        habits.checkIn(id, monday)
        assertTrue(fake.visible.isEmpty())
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `turned off, removed, archived and deleted all cancel`() = runBlocking {
        val id = habits.create(habit())
        habits.update(id, habit(reminder = HabitReminder(seven, enabled = false)))
        assertTrue(fake.alarms.isEmpty())
        habits.update(id, habit())
        assertEquals(monday.atTime(seven), alarm())
        habits.archive(id)
        assertTrue(fake.alarms.isEmpty())
        habits.restore(id)
        assertEquals(monday.atTime(seven), alarm())
        habits.update(id, habit(reminder = null))
        assertTrue(fake.alarms.isEmpty())
        habits.update(id, habit())
        habits.delete(id)
        assertTrue(fake.alarms.isEmpty())
    }

    @Test fun `a new time replaces the alarm and keeps its request code`() = runBlocking {
        val id = habits.create(habit())
        val before = reminderId()
        habits.update(id, habit(reminder = HabitReminder(LocalTime.of(21, 30))))
        assertEquals(before, reminderId())
        assertEquals(monday.atTime(21, 30), alarm())
    }

    // Todos (D02, D07)

    @Test fun `a todo reminder fires once`() = runBlocking {
        val id = todos.create(todo())
        assertEquals(monday.atTime(13, 0), alarm())
        fire()
        assertEquals(listOf(NoticeTarget.Todo(id, monday, LocalTime.of(14, 0))), fake.shown.map { it.target })
        assertTrue(fake.alarms.isEmpty())
        fake.scheduler.refreshAll()
        assertEquals(1, fake.shown.size)
    }

    @Test fun `done cancels and not done sets it again`() = runBlocking {
        val id = todos.create(todo())
        todos.setDone(id, true)
        assertTrue(fake.alarms.isEmpty())
        todos.setDone(id, false)
        assertEquals(monday.atTime(13, 0), alarm())
    }

    @Test fun `not done after the time has passed does not remind`() = runBlocking {
        val id = todos.create(todo())
        todos.setDone(id, true)
        now = monday.atTime(15, 0)
        todos.setDone(id, false)
        assertTrue(fake.alarms.isEmpty())
        assertTrue(fake.shown.isEmpty())
    }

    @Test fun `deleting a todo cancels its alarm`() = runBlocking {
        val id = todos.create(todo())
        todos.delete(id)
        assertTrue(fake.alarms.isEmpty())
    }

    @Test fun `moving a todo to tomorrow moves its reminder, and undo moves it back`() = runBlocking {
        val id = todos.create(todo())
        val previous = todos.moveToNextDay(listOf(id), monday)
        assertEquals(tuesday.atTime(13, 0), alarm())
        todos.restoreDueDates(previous, tuesday)
        assertEquals(monday.atTime(13, 0), alarm())
    }

    // Snooze (D13)

    @Test fun `snooze asks again in ten minutes and keeps tomorrow`() = runBlocking {
        habits.create(habit())
        fire()
        now = monday.atTime(7, 3, 20)
        fake.scheduler.snooze(reminderId())
        assertTrue(fake.visible.isEmpty())
        assertEquals(monday.atTime(7, 13, 20), alarm())
        fire()
        assertEquals(2, fake.shown.size)
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `a snooze survives other refreshes`() = runBlocking {
        habits.create(habit())
        fire()
        now = monday.atTime(7, 0, 5)
        fake.scheduler.snooze(reminderId())
        fake.scheduler.refreshAll()
        assertEquals(monday.atTime(7, 10, 5), alarm())
    }

    @Test fun `checking in ends a snooze`() = runBlocking {
        val id = habits.create(habit())
        fire()
        now = monday.atTime(7, 0, 5)
        fake.scheduler.snooze(reminderId())
        habits.checkIn(id, monday)
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `a snooze across midnight is dropped, as yesterday cannot be checked in`() = runBlocking {
        habits.create(habit(reminder = HabitReminder(LocalTime.of(23, 55))))
        fire()
        now = monday.atTime(23, 55, 30)
        fake.scheduler.snooze(reminderId())
        fire()
        assertEquals(1, fake.shown.size)
        assertEquals(tuesday.atTime(23, 55), alarm())
    }

    @Test fun `a todo can be snoozed`() = runBlocking {
        todos.create(todo())
        fire()
        now = monday.atTime(13, 0, 5)
        fake.scheduler.snooze(reminderId())
        assertEquals(monday.atTime(13, 10, 5), alarm())
        fire()
        assertEquals(2, fake.shown.size)
        assertTrue(fake.alarms.isEmpty())
    }

    // Reboot, clock and zone (D08, D14), background check (D09)

    @Test fun `after a reboot every alarm is set again`() = runBlocking {
        habits.create(habit())
        todos.create(todo())
        val before = fake.alarms.toMap()
        fake.alarms.clear()
        fake.scheduler.refreshAll()
        assertEquals(before, fake.alarms)
    }

    @Test fun `reminders missed while the phone was off show once`() = runBlocking {
        habits.create(habit())
        todos.create(todo())
        fake.alarms.clear()
        now = monday.atTime(18, 0)
        fake.scheduler.refreshAll()
        fake.scheduler.refreshAll()
        assertEquals(2, fake.shown.size)
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `a habit reminder missed on an earlier day is dropped`() = runBlocking {
        habits.create(habit())
        now = tuesday.atTime(6, 0)
        fake.scheduler.refreshAll()
        assertTrue(fake.shown.isEmpty())
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `seven stays seven in another time zone`() = runBlocking {
        habits.create(habit())
        todos.create(todo())
        val before = fake.alarms.values.toList()
        zoneId = ZoneId.of("Asia/Tokyo")
        fake.scheduler.refreshAll()
        assertEquals(before.map { it - 2 * 3_600_000L }, fake.alarms.values.toList())
        assertEquals(monday.atTime(seven), alarm())
    }

    // Master switch (D05)

    @Test fun `the master switch cancels every alarm and sets them again`() = runBlocking {
        habits.create(habit())
        todos.create(todo())
        val before = fake.alarms.toMap()
        fake.settings.setNotificationsEnabled(false)
        fake.scheduler.refreshAll()
        assertTrue(fake.alarms.isEmpty())
        fake.settings.setNotificationsEnabled(true)
        fake.scheduler.refreshAll()
        assertEquals(before, fake.alarms)
    }

    @Test fun `reminders that passed while the switch was off are not shown`() = runBlocking {
        habits.create(habit())
        fake.settings.setNotificationsEnabled(false)
        fake.scheduler.refreshAll()
        now = monday.atTime(18, 0)
        fake.settings.setNotificationsEnabled(true)
        fake.scheduler.refreshAll()
        assertTrue(fake.shown.isEmpty())
    }

    @Test fun `a snoozed todo is still asked again after the switch goes off and on`() = runBlocking {
        todos.create(todo())
        fire()
        now = monday.atTime(13, 0, 5)
        fake.scheduler.snooze(reminderId())
        settings.setNotificationsEnabled(false)
        assertTrue(fake.alarms.isEmpty())
        now = monday.atTime(13, 4)
        settings.setNotificationsEnabled(true)
        assertEquals(monday.atTime(13, 10, 5), alarm())
        fire()
        assertEquals(2, fake.shown.size)
    }

    @Test fun `a snoozed habit is still asked again after the switch goes off and on`() = runBlocking {
        habits.create(habit())
        fire()
        now = monday.atTime(7, 0, 5)
        fake.scheduler.snooze(reminderId())
        settings.setNotificationsEnabled(false)
        assertTrue(fake.alarms.isEmpty())
        settings.setNotificationsEnabled(true)
        assertEquals(monday.atTime(7, 10, 5), alarm())
        fire()
        assertEquals(tuesday.atTime(seven), alarm())
    }

    @Test fun `a snooze that passed while the switch was off is not shown`() = runBlocking {
        todos.create(todo())
        fire()
        now = monday.atTime(13, 0, 5)
        fake.scheduler.snooze(reminderId())
        settings.setNotificationsEnabled(false)
        now = monday.atTime(13, 30)
        settings.setNotificationsEnabled(true)
        assertEquals(1, fake.shown.size)
        assertTrue(fake.alarms.isEmpty())
    }

    @Test fun `done while the switch is off ends a snooze`() = runBlocking {
        val id = todos.create(todo())
        fire()
        now = monday.atTime(13, 0, 5)
        fake.scheduler.snooze(reminderId())
        settings.setNotificationsEnabled(false)
        todos.setDone(id, true)
        settings.setNotificationsEnabled(true)
        assertTrue(fake.alarms.isEmpty())
        assertEquals(1, fake.shown.size)
    }

    @Test fun `an alarm of a deleted reminder does nothing`() = runBlocking {
        fake.scheduler.onAlarm(99)
        assertTrue(fake.shown.isEmpty())
        assertNull(db.reminderDao().getById(99))
    }

    private fun habit(reminder: HabitReminder? = HabitReminder(seven), targetCount: Int = 1) = HabitDraft(
        name = "Read",
        description = null,
        color = "pink",
        icon = "book",
        daysMask = DaysMask.EVERY_DAY,
        startDate = monday,
        targetCount = targetCount,
        reminder = reminder,
    )

    private fun todo() = TodoDraft(
        title = "Send slides",
        dueDate = monday,
        dueTime = LocalTime.of(14, 0),
        reminder = TodoReminder(monday.atTime(13, 0)),
    )

    /** The first reminder's alarm, in local time. */
    private fun alarm(): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(fake.alarms.getValue(reminderId())), zoneId)

    private fun reminderId(): Int = runBlocking { db.reminderDao().getAll().minOf { it.id } }

    /** Moves the clock to the first reminder's alarm and rings it, as AlarmManager does: the alarm is used up. */
    private suspend fun fire() {
        val id = reminderId()
        now = LocalDateTime.ofInstant(Instant.ofEpochMilli(fake.alarms.remove(id)!!), zoneId)
        fake.scheduler.onAlarm(id)
    }
}
