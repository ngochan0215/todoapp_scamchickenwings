package com.scamchickenwings.todoapp.data.repository

import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.reminder.FakeReminders
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Clock
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class HabitRepositoryTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val monWedFri = DaysMask.of(listOf(MONDAY, WEDNESDAY, FRIDAY))

    private var today = monday
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = today.atTime(9, 0).toInstant(ZoneOffset.UTC)
    }

    private lateinit var db: AppDatabase
    private lateinit var repository: HabitRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        repository = HabitRepository(db, TodayProvider(clock), clock, FakeReminders(db, clock).repository, FakeCalendarSyncScheduler())
    }

    @After fun tearDown() = db.close()

    // Create (A01, A06)

    @Test fun `create saves the habit and its first schedule`() = runBlocking {
        val id = repository.create(draft(name = "  Read  ", description = " ", daysMask = monWedFri))

        val habit = repository.observeHabit(id).first()!!
        assertEquals("Read", habit.name)
        assertNull(habit.description)
        assertEquals(monWedFri, habit.daysMask)
        assertEquals(listOf(monday to monWedFri), schedules(id))
    }

    @Test fun `new habits go to the end of the list`() = runBlocking {
        repository.create(draft(name = "First"))
        repository.create(draft(name = "Second"))
        assertEquals(listOf("First", "Second"), repository.observeHabits().first().map { it.name })
    }

    @Test fun `create reports every invalid field and saves nothing`() = runBlocking {
        val invalid = draft(name = " ", description = "x".repeat(201), daysMask = 0, startDate = monday.minusDays(1))
        assertRejected(
            HabitError.NAME_EMPTY,
            HabitError.DESCRIPTION_TOO_LONG,
            HabitError.NO_DAYS_SELECTED,
            HabitError.START_DATE_IN_PAST,
        ) { repository.create(invalid) }
        assertRejected(HabitError.NAME_TOO_LONG) { repository.create(draft(name = "x".repeat(51))) }
        assertTrue(db.habitDao().getAll().isEmpty())
    }

    // Edit (A04)

    @Test fun `changing the days keeps the old schedule for earlier days`() = runBlocking {
        val id = repository.create(draft(daysMask = monWedFri))
        today = tuesday
        repository.update(id, draft(daysMask = DaysMask.EVERY_DAY))

        assertEquals(listOf(monday to monWedFri, tuesday to DaysMask.EVERY_DAY), schedules(id))
        assertEquals(DaysMask.EVERY_DAY, repository.observeHabit(id).first()!!.daysMask)
    }

    @Test fun `two schedule edits on one day leave one row for that day`() = runBlocking {
        val id = repository.create(draft(daysMask = monWedFri))
        today = tuesday
        repository.update(id, draft(daysMask = DaysMask.EVERY_DAY))
        repository.update(id, draft(daysMask = DaysMask.bitOf(TUESDAY)))

        assertEquals(listOf(monday to monWedFri, tuesday to DaysMask.bitOf(TUESDAY)), schedules(id))
    }

    @Test fun `editing only the name adds no schedule and works after the start date has passed`() = runBlocking {
        val id = repository.create(draft())
        today = wednesday
        repository.update(id, draft(name = "Renamed"))

        assertEquals("Renamed", repository.observeHabit(id).first()!!.name)
        assertEquals(1, schedules(id).size)
    }

    @Test fun `changing the days before the habit starts replaces its first schedule`() = runBlocking {
        val id = repository.create(draft(startDate = wednesday))
        repository.update(id, draft(startDate = wednesday, daysMask = monWedFri))
        assertEquals(listOf(wednesday to monWedFri), schedules(id))
    }

    @Test fun `moving the start date later is rejected when there are earlier logs`() = runBlocking {
        val id = repository.create(draft())
        repository.checkIn(id, monday)
        today = tuesday
        assertRejected(HabitError.START_DATE_AFTER_CHECK_IN) {
            repository.update(id, draft(name = "Renamed", startDate = tuesday, daysMask = monWedFri))
        }
        val habit = repository.observeHabit(id).first()!!
        assertEquals("Read", habit.name)
        assertEquals(monday, habit.startDate)
        assertEquals(listOf(monday to DaysMask.EVERY_DAY), schedules(id))
    }

    @Test fun `moving the start date later drops the schedules before it`() = runBlocking {
        val id = repository.create(draft(daysMask = monWedFri))
        today = tuesday
        repository.update(id, draft(daysMask = DaysMask.EVERY_DAY))
        today = wednesday
        repository.update(id, draft(startDate = wednesday))

        assertEquals(wednesday, repository.observeHabit(id).first()!!.startDate)
        assertEquals(listOf(wednesday to DaysMask.EVERY_DAY), schedules(id))
    }

    @Test fun `the start date can move earlier but not into the past`() = runBlocking {
        val id = repository.create(draft(startDate = wednesday))
        repository.update(id, draft(startDate = tuesday))
        assertEquals(listOf(tuesday to DaysMask.EVERY_DAY), schedules(id))

        assertRejected(HabitError.START_DATE_IN_PAST) {
            repository.update(id, draft(startDate = monday.minusDays(1)))
        }
    }

    @Test fun `editing a missing habit is rejected`() = runBlocking {
        assertRejected(HabitError.NOT_FOUND) { repository.update(99, draft()) }
    }

    // Delete (A05)

    @Test fun `delete removes the habit with its logs and schedules`() = runBlocking {
        val id = repository.create(draft())
        repository.checkIn(id, monday)
        repository.delete(id)

        assertNull(repository.observeHabit(id).first())
        assertTrue(db.habitLogDao().getAll().isEmpty())
        assertTrue(db.habitScheduleDao().getAll().isEmpty())
    }

    // Check in and undo (A07, A08)

    @Test fun `checking in twice keeps one log, and undo removes it`() = runBlocking {
        val id = repository.create(draft())
        repository.checkIn(id, monday)
        repository.checkIn(id, monday)
        assertEquals(listOf(id to 1), repository.observeLogsOn(monday).first().map { it.habitId to it.count })

        repository.undoCheckIn(id, monday)
        assertTrue(repository.observeLogsOn(monday).first().isEmpty())
    }

    @Test fun `checking in a skipped day marks it done`() = runBlocking {
        val id = repository.create(draft())
        db.habitLogDao().insert(
            HabitLogEntity(
                habitId = id, logDate = monday, status = HabitLogEntity.STATUS_SKIPPED, count = 0, loggedAt = 0,
            ),
        )
        repository.checkIn(id, monday)
        assertEquals(HabitLogStatus.DONE, repository.observeLogsOn(monday).first().single().status)
    }

    @Test fun `check-in on a future date, before the start date or on an unscheduled day is rejected`() = runBlocking {
        val notStarted = repository.create(draft(startDate = wednesday))
        val unscheduled = repository.create(draft(daysMask = DaysMask.bitOf(TUESDAY)))

        assertRejected(HabitError.NOT_TODAY) { repository.checkIn(unscheduled, tuesday) }
        assertRejected(HabitError.NOT_STARTED) { repository.checkIn(notStarted, monday) }
        assertRejected(HabitError.NOT_SCHEDULED) { repository.checkIn(unscheduled, monday) }
        assertTrue(db.habitLogDao().getAll().isEmpty())
    }

    @Test fun `a past day cannot be checked in or undone`() = runBlocking {
        val id = repository.create(draft())
        repository.checkIn(id, monday)
        today = wednesday

        assertRejected(HabitError.NOT_TODAY) { repository.checkIn(id, tuesday) }
        assertRejected(HabitError.NOT_TODAY) { repository.undoCheckIn(id, monday) }
        assertEquals(listOf(monday), db.habitLogDao().getAll().map { it.logDate })
    }

    // Skip and note (A13, A14)

    @Test fun `skip today saves a skipped log with its note, and undo removes it`() = runBlocking {
        val id = repository.create(draft())
        repository.skip(id, monday, note = "  ill  ")
        val log = repository.observeLogsOn(monday).first().single()
        assertEquals(HabitLogStatus.SKIPPED, log.status)
        assertEquals(0, log.count)
        assertEquals("ill", log.note)

        repository.undoCheckIn(id, monday)
        assertTrue(repository.observeLogsOn(monday).first().isEmpty())
    }

    @Test fun `skip follows the check-in rules`() = runBlocking {
        val unscheduled = repository.create(draft(daysMask = DaysMask.bitOf(TUESDAY)))
        assertRejected(HabitError.NOT_SCHEDULED) { repository.skip(unscheduled, monday) }
        assertRejected(HabitError.NOT_TODAY) { repository.skip(unscheduled, tuesday) }
        assertTrue(db.habitLogDao().getAll().isEmpty())
    }

    @Test fun `a check-in keeps its note, and a blank note does not replace it`() = runBlocking {
        val id = repository.create(draft())
        repository.checkIn(id, monday, note = "Chapter 3")
        repository.checkIn(id, monday, note = " ")
        assertEquals("Chapter 3", repository.observeLogsOn(monday).first().single().note)
    }

    @Test fun `a note over the limit is rejected`() = runBlocking {
        val id = repository.create(draft())
        assertRejected(HabitError.NOTE_TOO_LONG) { repository.checkIn(id, monday, note = "x".repeat(201)) }
        assertTrue(db.habitLogDao().getAll().isEmpty())
    }

    // Several times a day (A16)

    @Test fun `check-ins count up to the target, and undo takes one back`() = runBlocking {
        val id = repository.create(draft(targetCount = 3))
        repeat(4) { repository.checkIn(id, monday) }
        assertEquals(3, repository.observeLogsOn(monday).first().single().count)

        repository.undoCheckIn(id, monday)
        assertEquals(2, repository.observeLogsOn(monday).first().single().count)
        repeat(2) { repository.undoCheckIn(id, monday) }
        assertTrue(repository.observeLogsOn(monday).first().isEmpty())
    }

    @Test fun `changing the target adds a schedule row from today`() = runBlocking {
        val id = repository.create(draft(targetCount = 8))
        today = tuesday
        repository.update(id, draft(targetCount = 6))

        val rows = db.habitScheduleDao().getForHabit(id).map { it.effectiveFrom to it.targetCount }
        assertEquals(listOf(monday to 8, tuesday to 6), rows)
        assertEquals(6, repository.observeHabit(id).first()!!.targetCount)
    }

    @Test fun `a target outside 1 to 99 is rejected`() = runBlocking {
        assertRejected(HabitError.TARGET_OUT_OF_RANGE) { repository.create(draft(targetCount = 0)) }
        assertRejected(HabitError.TARGET_OUT_OF_RANGE) { repository.create(draft(targetCount = 100)) }
    }

    // Archive (A12) and order (A15)

    @Test fun `an archived habit leaves the list and comes back when restored`() = runBlocking {
        val id = repository.create(draft(name = "Gym"))
        repository.checkIn(id, monday)
        repository.archive(id)

        assertTrue(repository.observeHabits().first().isEmpty())
        assertEquals(listOf("Gym"), repository.observeArchived().first().map { it.name })
        assertEquals(1, db.habitLogDao().getAll().size)

        repository.restore(id)
        assertEquals(listOf("Gym"), repository.observeHabits().first().map { it.name })
        assertTrue(repository.observeArchived().first().isEmpty())
    }

    @Test fun `reorder saves the new display order`() = runBlocking {
        val a = repository.create(draft(name = "A"))
        val b = repository.create(draft(name = "B"))
        val c = repository.create(draft(name = "C"))
        repository.reorder(listOf(c, a, b))
        assertEquals(listOf("C", "A", "B"), repository.observeHabits().first().map { it.name })
    }

    private fun draft(
        name: String = "Read",
        description: String? = null,
        daysMask: Int = DaysMask.EVERY_DAY,
        startDate: LocalDate = monday,
        targetCount: Int = 1,
    ) = HabitDraft(
        name, description, icon = "book", color = "#4CAF50", daysMask = daysMask, startDate = startDate,
        targetCount = targetCount,
    )

    private suspend fun schedules(habitId: Long) =
        db.habitScheduleDao().getForHabit(habitId).map { it.effectiveFrom to it.daysMask }

    private suspend fun assertRejected(vararg errors: HabitError, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HabitRuleException) {
            assertEquals(errors.toSet(), e.errors)
            return
        }
        fail("Expected ${errors.toList()}")
    }
}
