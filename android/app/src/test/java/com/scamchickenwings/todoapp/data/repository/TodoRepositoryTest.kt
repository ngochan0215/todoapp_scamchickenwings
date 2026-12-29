package com.scamchickenwings.todoapp.data.repository

import androidx.room.Room
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TodoRepositoryTest {
    private val offset: ZoneId = ZoneOffset.ofHours(7)
    private val monday = LocalDate.of(2026, 12, 14)
    private val sunday = monday.plusDays(6)

    private var now: LocalDateTime = monday.atTime(9, 0)
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = offset
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now.atZone(offset).toInstant()
    }

    private lateinit var db: AppDatabase
    private lateinit var reminders: FakeReminders
    private lateinit var repository: TodoRepository
    private val calendarSync = FakeCalendarSyncScheduler()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        reminders = FakeReminders(db, clock)
        repository = TodoRepository(db, clock, reminders.repository, calendarSync)
    }

    @After fun tearDown() = db.close()

    // Create and edit (B01, B04, B07)

    @Test fun `create trims the text and fills title_search`() = runBlocking {
        val id = repository.create(TodoDraft(title = "  Học tiếng Anh ", description = " ", dueDate = monday))

        val todo = repository.observeTodo(id).first()!!
        assertEquals("Học tiếng Anh", todo.title)
        assertNull(todo.description)
        assertEquals(TodoPriority.MEDIUM, todo.priority)
        assertEquals(monday, todo.dueDate)
        assertFalse(todo.isDone)
        assertEquals("hoc tieng anh", db.todoDao().getById(id)!!.titleSearch)
    }

    @Test fun `create reports every invalid field and saves nothing`() = runBlocking {
        val invalid = TodoDraft(title = " ", dueTime = LocalTime.of(8, 0))
        try {
            repository.create(invalid)
            fail("expected TodoRuleException")
        } catch (e: TodoRuleException) {
            assertEquals(setOf(TodoError.TITLE_EMPTY, TodoError.TIME_WITHOUT_DATE), e.errors)
        }
        assertTrue(repository.observeTodos().first().isEmpty())
    }

    @Test fun `a title over 100 characters is rejected`() = runBlocking {
        repository.create(TodoDraft(title = "x".repeat(100)))
        try {
            repository.create(TodoDraft(title = "x".repeat(101)))
            fail("expected TodoRuleException")
        } catch (e: TodoRuleException) {
            assertEquals(setOf(TodoError.TITLE_TOO_LONG), e.errors)
        }
    }

    @Test fun `editing the title updates title_search and keeps the done state`() = runBlocking {
        val id = repository.create(TodoDraft(title = "Buy milk"))
        repository.setDone(id, true)
        val doneAt = repository.observeTodo(id).first()!!.doneAt

        now = now.plusHours(1)
        repository.update(id, TodoDraft(title = "Đi chợ", priority = TodoPriority.HIGH, dueDate = monday, dueTime = LocalTime.of(18, 0)))

        val todo = repository.observeTodo(id).first()!!
        assertEquals("Đi chợ", todo.title)
        assertEquals(TodoPriority.HIGH, todo.priority)
        assertEquals(LocalTime.of(18, 0), todo.dueTime)
        assertTrue(todo.isDone)
        assertEquals(doneAt, todo.doneAt)
        assertEquals("di cho", db.todoDao().getById(id)!!.titleSearch)
    }

    @Test fun `editing a missing todo is rejected`() = runBlocking {
        try {
            repository.update(42, TodoDraft(title = "Ghost"))
            fail("expected TodoRuleException")
        } catch (e: TodoRuleException) {
            assertEquals(setOf(TodoError.NOT_FOUND), e.errors)
        }
    }

    // Done and delete (B05, B06)

    @Test fun `marking done sets done_at and marking not done clears it`() = runBlocking {
        val id = repository.create(TodoDraft(title = "Pay rent"))

        repository.setDone(id, true)
        val done = repository.observeTodo(id).first()!!
        assertTrue(done.isDone)
        assertEquals(clock.millis(), done.doneAt)

        repository.setDone(id, false)
        val undone = repository.observeTodo(id).first()!!
        assertFalse(undone.isDone)
        assertNull(undone.doneAt)
    }

    @Test fun `marking done twice keeps the first done_at`() = runBlocking {
        val id = repository.create(TodoDraft(title = "Pay rent"))
        repository.setDone(id, true)
        val first = repository.observeTodo(id).first()!!.doneAt

        now = now.plusDays(1)
        repository.setDone(id, true)
        assertEquals(first, repository.observeTodo(id).first()!!.doneAt)
    }

    @Test fun `delete removes the todo`() = runBlocking {
        val id = repository.create(TodoDraft(title = "Pay rent"))
        repository.delete(id)
        assertNull(repository.observeTodo(id).first())
    }

    // Lists and search (B02, B09, C03, C05)

    @Test fun `the list is ordered by deadline with undated todos last`() = runBlocking {
        now = monday.atTime(7, 0)
        repository.create(TodoDraft(title = "No date"))
        repository.create(TodoDraft(title = "Wednesday", dueDate = monday.plusDays(2)))
        repository.create(TodoDraft(title = "Monday evening", dueDate = monday, dueTime = LocalTime.of(18, 0)))
        repository.create(TodoDraft(title = "Monday morning", dueDate = monday, dueTime = LocalTime.of(8, 0)))

        assertEquals(
            listOf("Monday morning", "Monday evening", "Wednesday", "No date"),
            repository.observeTodos().first().map { it.title },
        )
    }

    private suspend fun assertRejected(error: TodoError, block: suspend () -> Unit) {
        try {
            block()
            fail("expected TodoRuleException")
        } catch (e: TodoRuleException) {
            assertEquals(setOf(error), e.errors)
        }
    }

    /** A todo that is overdue now: it was created on its due day, as only today or later can be picked. */
    private suspend fun createOverdue(title: String, due: LocalDate): Long {
        val today = now
        now = due.atTime(8, 0)
        val id = repository.create(TodoDraft(title = title, dueDate = due))
        now = today
        return id
    }

    @Test fun `a deadline before today is refused`() = runBlocking {
        assertRejected(TodoError.DATE_IN_PAST) {
            repository.create(TodoDraft(title = "Yesterday", dueDate = monday.minusDays(1)))
        }
        assertTrue(repository.observeTodos().first().isEmpty())
    }

    @Test fun `an earlier time today is refused, a later one is not`() = runBlocking {
        assertRejected(TodoError.TIME_IN_PAST) {
            repository.create(TodoDraft(title = "Standup", dueDate = monday, dueTime = LocalTime.of(8, 30)))
        }
        repository.create(TodoDraft(title = "Standup", dueDate = monday, dueTime = LocalTime.of(9, 30)))
        assertEquals(1, repository.observeTodos().first().size)
    }

    @Test fun `an end time is saved, survives a move to the next day and can be removed`() = runBlocking {
        val lesson = TodoDraft(title = "Lesson", dueDate = monday, dueTime = LocalTime.of(14, 0), endTime = LocalTime.of(15, 30))
        val id = repository.create(lesson)
        repository.moveToNextDay(listOf(id), monday)
        val moved = repository.observeTodo(id).first()!!
        assertEquals(LocalTime.of(14, 0) to LocalTime.of(15, 30), moved.dueTime to moved.endTime)
        repository.update(id, lesson.copy(endTime = null))
        assertEquals(null, repository.observeTodo(id).first()!!.endTime)
        assertRejected(TodoError.END_NOT_AFTER_START) { repository.create(lesson.copy(endTime = LocalTime.of(13, 0))) }
    }

    @Test fun `an overdue todo keeps its date when edited but cannot move to another past day`() = runBlocking {
        val id = createOverdue("Report", monday.minusDays(3))

        repository.update(id, TodoDraft(title = "Final report", dueDate = monday.minusDays(3)))
        assertEquals("Final report", repository.observeTodo(id).first()!!.title)
        assertRejected(TodoError.DATE_IN_PAST) {
            repository.update(id, TodoDraft(title = "Final report", dueDate = monday.minusDays(1)))
        }
        repository.update(id, TodoDraft(title = "Final report", dueDate = monday))
        assertEquals(monday, repository.observeTodo(id).first()!!.dueDate)
    }

    @Test fun `due by today lists open todos due today or earlier, overdue first`() = runBlocking {
        repository.create(TodoDraft(title = "Today", dueDate = monday))
        createOverdue("Last week", monday.minusDays(7))
        repository.create(TodoDraft(title = "Tomorrow", dueDate = monday.plusDays(1)))
        repository.create(TodoDraft(title = "No date"))
        val done = createOverdue("Done yesterday", monday.minusDays(1))
        repository.setDone(done, true)

        assertEquals(listOf("Last week", "Today"), repository.observeDueBy(monday).first().map { it.title })
    }

    @Test fun `searching hoc finds Học tiếng Anh`() = runBlocking {
        repository.create(TodoDraft(title = "Học tiếng Anh"))
        repository.create(TodoDraft(title = "Buy milk"))

        assertEquals(listOf("Học tiếng Anh"), repository.search("hoc").first().map { it.title })
        assertEquals(listOf("Học tiếng Anh"), repository.search(" HỌC ").first().map { it.title })
    }

    @Test fun `a todo done at 23 59 30 on the last day of the week counts in that week`() = runBlocking {
        val id = repository.create(TodoDraft(title = "Weekly review"))
        now = sunday.atTime(23, 59, 30)
        repository.setDone(id, true)

        assertEquals(1, repository.observeDoneCount(monday, sunday.plusDays(1)).first())
        assertEquals(0, repository.observeDoneCount(sunday.plusDays(1), sunday.plusDays(8)).first())
    }

    // S04's default list, the Done history and "Jump to a day" (B10)

    private suspend fun doneAt(title: String, at: LocalDateTime, due: LocalDate? = null): Long {
        // Created on its due day at the latest, so the deadline was not in the past then.
        now = due?.atStartOfDay()?.let { minOf(it, at) } ?: at
        val id = repository.create(TodoDraft(title = title, dueDate = due))
        now = at
        repository.setDone(id, true)
        return id
    }

    @Test fun `the default list has open todos and those done today, not older done ones`() = runBlocking {
        repository.create(TodoDraft(title = "Open"))
        doneAt("Done last night", monday.minusDays(1).atTime(23, 59))
        doneAt("Done this morning", monday.atTime(0, 0))
        now = monday.atTime(12, 0)

        assertEquals(
            setOf("Open", "Done this morning"),
            repository.observeOpenAndDoneOn(monday).first().map { it.title }.toSet(),
        )
    }

    @Test fun `the Done history starts at a date, newest first, and knows the first done day`() = runBlocking {
        doneAt("November", LocalDate.of(2026, 11, 29).atTime(10, 0))
        doneAt("Early December", LocalDate.of(2026, 12, 1).atTime(8, 0))
        doneAt("Late December", LocalDate.of(2026, 12, 14).atTime(8, 0))
        repository.create(TodoDraft(title = "Still open"))

        assertEquals(
            listOf("Late December", "Early December"),
            repository.observeDoneSince(LocalDate.of(2026, 12, 1)).first().map { it.title },
        )
        assertEquals(LocalDate.of(2026, 11, 29), repository.observeFirstDoneDay().first())
    }

    @Test fun `done days are local days of the month`() = runBlocking {
        doneAt("Late on the 30th", LocalDate.of(2026, 11, 30).atTime(23, 30))
        doneAt("First of December", LocalDate.of(2026, 12, 1).atTime(0, 10))

        assertEquals(setOf(LocalDate.of(2026, 11, 30)), repository.observeDoneDays(java.time.YearMonth.of(2026, 11)).first())
        assertEquals(setOf(LocalDate.of(2026, 12, 1)), repository.observeDoneDays(java.time.YearMonth.of(2026, 12)).first())
    }

    @Test fun `a day has the todos done that day and those due that day`() = runBlocking {
        val day = LocalDate.of(2026, 11, 29)
        doneAt("Done that day", day.atTime(10, 0))
        doneAt("Due that day, done later", LocalDate.of(2026, 12, 1).atTime(9, 0), due = day)
        createOverdue("Due that day, still open", day)
        doneAt("Done the next day", day.plusDays(1).atTime(0, 0))
        createOverdue("Due the day before", day.minusDays(1))

        assertEquals(
            setOf("Done that day", "Due that day, done later", "Due that day, still open"),
            repository.observeOnDay(day).first().map { it.title }.toSet(),
        )
    }

    // Evening tear-off (G01)

    @Test fun `tear-off moves open todos due today or earlier to tomorrow and keeps their time`() = runBlocking {
        val wednesday = monday.plusDays(2)
        val overdue = createOverdue("Overdue", monday)
        now = wednesday.atTime(9, 0)
        val timed = repository.create(TodoDraft(title = "Meeting", dueDate = wednesday, dueTime = LocalTime.of(14, 0)))
        val later = repository.create(TodoDraft(title = "Friday", dueDate = wednesday.plusDays(2)))
        val done = repository.create(TodoDraft(title = "Done", dueDate = wednesday))
        repository.setDone(done, true)
        now = wednesday.atTime(19, 0)

        val moved = repository.moveToNextDay(listOf(overdue, timed, later, done, 999L), wednesday)

        val thursday = wednesday.plusDays(1)
        assertEquals(mapOf(overdue to monday, timed to wednesday), moved)
        assertEquals(thursday, repository.observeTodo(overdue).first()!!.dueDate)
        val meeting = repository.observeTodo(timed).first()!!
        assertEquals(thursday, meeting.dueDate)
        assertEquals(LocalTime.of(14, 0), meeting.dueTime)
        assertEquals(wednesday.plusDays(2), repository.observeTodo(later).first()!!.dueDate)
        assertEquals(wednesday, repository.observeTodo(done).first()!!.dueDate)
    }

    @Test fun `undo of a tear-off puts the old dates back, but not over a later change`() = runBlocking {
        val wednesday = monday.plusDays(2)
        val overdue = createOverdue("Overdue", monday)
        now = wednesday.atTime(9, 0)
        val today = repository.create(TodoDraft(title = "Today", dueDate = wednesday))
        now = wednesday.atTime(19, 0)
        val moved = repository.moveToNextDay(listOf(overdue, today), wednesday)
        // The user gives one of them another day before pressing Undo.
        repository.update(today, TodoDraft(title = "Today", dueDate = sunday))

        repository.restoreDueDates(moved, movedTo = wednesday.plusDays(1))

        assertEquals(monday, repository.observeTodo(overdue).first()!!.dueDate)
        assertEquals(sunday, repository.observeTodo(today).first()!!.dueDate)
    }

    // Reminder (D07) and Google Calendar (G07) together

    @Test fun `every change updates the alarm and asks for a calendar sync`() = runBlocking {
        fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).atZone(offset).toInstant().toEpochMilli()
        fun check(what: String, syncs: Int, alarm: Long?) {
            assertEquals("$what: syncs", syncs, calendarSync.requests)
            assertEquals("$what: alarms", listOfNotNull(alarm), reminders.alarms.values.toList())
        }
        val tuesday = monday.plusDays(1)
        val draft = TodoDraft(
            title = "Lesson",
            dueDate = monday,
            dueTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(15, 0),
            reminder = TodoReminder(monday.atTime(13, 0)),
        )

        val id = repository.create(draft)
        check("create", 1, at(monday, 13))
        repository.update(id, draft.copy(reminder = TodoReminder(monday.atTime(12, 0))))
        check("update", 2, at(monday, 12))
        assertEquals(LocalTime.of(15, 0), repository.observeTodo(id).first()!!.endTime)
        val moved = repository.moveToNextDay(listOf(id), monday)
        check("move", 3, at(tuesday, 12))
        repository.restoreDueDates(moved, movedTo = tuesday)
        check("undo", 4, at(monday, 12))
        repository.setDone(id, true)
        check("done", 5, null)
        repository.setDone(id, false)
        check("not done", 6, at(monday, 12))
        repository.delete(id)
        check("delete", 7, null)
    }

    @Test fun `percent and underscore are searched as plain characters`() = runBlocking {
        repository.create(TodoDraft(title = "Save 50% on rent"))
        repository.create(TodoDraft(title = "Buy milk"))
        assertEquals(listOf("Save 50% on rent"), repository.search("%").first().map { it.title })
        assertTrue(repository.search("_").first().isEmpty())
    }

    // Repeat (B13)

    private val weekly = TodoDraft(
        title = "Water plants",
        priority = TodoPriority.HIGH,
        dueDate = monday,
        dueTime = LocalTime.of(18, 0),
        repeatDaysMask = DaysMask.of(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        reminder = TodoReminder(monday.atTime(17, 0)),
    )

    @Test fun `finishing a repeating todo adds the next one with its reminder`() = runBlocking {
        val id = repository.create(weekly)
        val thursday = monday.plusDays(3)

        assertEquals(thursday, repository.setDone(id, true))
        val next = repository.observeTodos().first().single { !it.isDone }
        assertEquals(weekly.title to weekly.priority, next.title to next.priority)
        assertEquals(thursday to weekly.dueTime, next.dueDate to next.dueTime)
        assertEquals(weekly.repeatDaysMask, next.repeatDaysMask)
        assertEquals(
            listOf(thursday.atTime(17, 0).atZone(offset).toInstant().toEpochMilli()),
            reminders.alarms.values.toList(),
        )
        assertNull("done twice adds nothing", repository.setDone(id, true))
        assertEquals(2, repository.observeTodos().first().size)
    }

    @Test fun `undo takes the next one away again, with its alarm`() = runBlocking {
        val id = repository.create(weekly)
        repository.setDone(id, true)
        repository.setDone(id, false)

        assertEquals(listOf(id), repository.observeTodos().first().map { it.id })
        assertEquals(
            listOf(monday.atTime(17, 0).atZone(offset).toInstant().toEpochMilli()),
            reminders.alarms.values.toList(),
        )
    }

    @Test fun `undo keeps a next one that was edited since`() = runBlocking {
        val id = repository.create(weekly)
        repository.setDone(id, true)
        val next = repository.observeTodos().first().single { !it.isDone }
        now = now.plusMinutes(5)
        repository.update(next.id, weekly.copy(title = "Water the balcony", dueDate = next.dueDate, reminder = null))
        repository.setDone(id, false)

        assertEquals(setOf(id, next.id), repository.observeTodos().first().map { it.id }.toSet())
    }
}
