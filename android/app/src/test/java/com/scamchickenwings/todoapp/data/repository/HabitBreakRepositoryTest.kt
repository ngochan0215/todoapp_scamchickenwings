package com.scamchickenwings.todoapp.data.repository

import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.domain.model.BreakError
import com.scamchickenwings.todoapp.domain.model.BreakRuleException
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** G03. */
@RunWith(RobolectricTestRunner::class)
class HabitBreakRepositoryTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private var today = monday
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = today.atTime(9, 0).toInstant(ZoneOffset.UTC)
    }
    private val sync = FakeCalendarSyncScheduler()
    private lateinit var db: AppDatabase
    private lateinit var reminders: FakeReminders
    private lateinit var habits: HabitRepository
    private lateinit var breaks: HabitBreakRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        reminders = FakeReminders(db, clock)
        habits = HabitRepository(db, TodayProvider(clock), clock, reminders.repository, sync)
        breaks = HabitBreakRepository(db, TodayProvider(clock), clock, reminders.repository, sync)
    }

    @After fun tearDown() = db.close()

    private suspend fun rows() = db.habitBreakDao().getAll().map { it.startDate to it.endDate }
    private suspend fun newHabit() = habits.create(
        HabitDraft(name = "Read", icon = "star", color = "#FF5C93", startDate = today, reminder = HabitReminder(LocalTime.of(21, 0))),
    )

    @Test fun `a break pauses reminders and comes back as skipped days`() = runBlocking {
        val id = newHabit()
        breaks.save(HabitBreak(monday, monday.plusDays(9)))
        val back = monday.plusDays(10).atTime(21, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(listOf(back), reminders.alarms.values.toList())
        val log = habits.observeLogsOn(monday).first().single()
        assertEquals(HabitLogStatus.SKIPPED, log.status)
        assertTrue(log.onBreak)
        assertTrue("nothing is written", db.habitLogDao().getAll().isEmpty())

        habits.checkIn(id, monday)
        assertEquals(HabitLogStatus.DONE, habits.observeLogsOf(id).first().single { it.date == monday }.status)

        breaks.end()
        assertNull(breaks.observeOpen(monday).first())
        assertEquals(monday.plusDays(1).atTime(21, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), reminders.alarms.values.single())
    }

    @Test fun `ending a break early keeps the days that are over`() = runBlocking {
        breaks.save(HabitBreak(monday, monday.plusDays(5)))
        today = monday.plusDays(2)
        breaks.end()
        assertEquals(listOf(monday to monday.plusDays(1)), rows())
        breaks.save(HabitBreak(today, today))
        assertEquals(listOf(monday to monday.plusDays(1), today to today), rows())
    }

    @Test fun `there is one open break, and its days that are over stay`() = runBlocking {
        breaks.save(HabitBreak(monday.plusDays(3), monday.plusDays(4)))
        breaks.save(HabitBreak(monday, monday.plusDays(4)))
        assertEquals(listOf(monday to monday.plusDays(4)), rows())
        today = monday.plusDays(1)
        breaks.save(HabitBreak(today, monday.plusDays(6)))
        assertEquals(listOf(monday to monday.plusDays(6)), rows())
    }

    @Test fun `a break that breaks a rule is not saved`() {
        val error = assertThrows(BreakRuleException::class.java) {
            runBlocking { breaks.save(HabitBreak(monday.minusDays(1), monday)) }
        }
        assertEquals(setOf(BreakError.START_IN_PAST), error.errors)
        assertFalse(runBlocking { rows() }.isNotEmpty())
    }
}
