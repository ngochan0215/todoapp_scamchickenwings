package com.scamchickenwings.todoapp.data.repository

import android.app.PendingIntent
import android.content.Intent
import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.calendar.AccessResult
import com.scamchickenwings.todoapp.data.calendar.CalendarApiException
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarAccess
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.calendar.FakeGoogleCalendarApi
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.CalendarLink
import com.scamchickenwings.todoapp.domain.model.CalendarProblem
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CalendarRepositoryTest {
    private val offset = ZoneOffset.ofHours(7)
    private val today = LocalDate.of(2026, 12, 14)
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(offset), offset)

    private val api = FakeGoogleCalendarApi()
    private val access = FakeCalendarAccess()
    private val scheduler = FakeCalendarSyncScheduler()
    private val store = SettingsDataStore(InMemoryDataStore())
    private lateinit var db: AppDatabase
    private lateinit var todos: TodoRepository
    private lateinit var repository: CalendarRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        todos = TodoRepository(db, clock, FakeReminders(db, clock).repository, scheduler)
        repository = CalendarRepository(db, store, access, api, scheduler, TodayProvider(clock), clock)
    }

    @After fun tearDown() = db.close()

    private suspend fun connect() = assertTrue(repository.connect(AccessResult.Granted("good"), "Todo App"))
    private suspend fun link() = store.calendarLink.first()
    private suspend fun rows() = db.calendarEventDao().getForTodos()
    private suspend fun sync() = repository.sync()
    private fun titles() = api.events.map { it.substringAfter("\"summary\":\"").substringBefore('"') }.sorted()

    // Connect (G06)

    @Test fun `nothing is sent before connecting`() = runBlocking {
        todos.create(TodoDraft(title = "A", dueDate = today))
        assertEquals(CalendarSyncResult.DONE, sync())
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `connecting makes a calendar and asks for a sync that sends todos with a deadline`() = runBlocking {
        todos.create(TodoDraft(title = "A", dueDate = today))
        todos.create(TodoDraft(title = "No deadline"))
        scheduler.requests = 0
        connect()
        assertEquals(1, scheduler.requests)
        assertEquals(CalendarSyncResult.DONE, sync())
        assertEquals(listOf("A"), titles())
        assertEquals(CalendarLink(true, "calendar1", null, clock.millis()), link())
    }

    @Test fun `connecting offline fails and stays disconnected`() = runBlocking {
        api.offline = true
        assertFalse(repository.connect(AccessResult.Granted("good"), "Todo App"))
        assertEquals(CalendarLink(), link())
    }

    // Changes (G07)

    @Test fun `edit, done, no deadline and delete follow the todo`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        todos.update(id, TodoDraft(title = "B", dueDate = today))
        sync()
        assertEquals(listOf("B"), titles())
        todos.setDone(id, true)
        sync()
        assertEquals(listOf("✓ B"), titles())
        todos.update(id, TodoDraft(title = "B"))
        sync()
        assertTrue(api.events.isEmpty())
        todos.update(id, TodoDraft(title = "B", dueDate = today))
        sync()
        assertEquals(listOf("✓ B"), titles())
        todos.delete(id)
        sync()
        assertTrue(api.events.isEmpty())
        assertTrue(rows().isEmpty())
    }

    @Test fun `every write asks for a sync`() = runBlocking {
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        assertEquals(1, scheduler.requests)
        todos.update(id, TodoDraft(title = "B", dueDate = today))
        assertEquals(2, scheduler.requests)
        val moved = todos.moveToNextDay(listOf(id), today)
        assertEquals(3, scheduler.requests)
        todos.restoreDueDates(moved, today.plusDays(1))
        assertEquals(4, scheduler.requests)
        todos.setDone(id, true)
        assertEquals(5, scheduler.requests)
        todos.delete(id)
        assertEquals(6, scheduler.requests)
    }

    @Test fun `a sync without changes sends nothing`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        api.calls.clear()
        sync()
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `created and deleted offline sends nothing`() = runBlocking {
        connect()
        api.offline = true
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        todos.delete(id)
        api.offline = false
        api.calls.clear()
        sync()
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `deleted offline after syncing removes its event later`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        api.offline = true
        todos.delete(id)
        assertEquals(CalendarSyncResult.RETRY, sync())
        assertEquals(1, api.events.size)
        api.offline = false
        assertEquals(CalendarSyncResult.DONE, sync())
        assertTrue(api.events.isEmpty())
    }

    @Test fun `a lost answer does not make a second event`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        api.loseNextAnswer = true
        assertEquals(CalendarSyncResult.RETRY, sync())
        todos.update(id, TodoDraft(title = "B", dueDate = today))
        sync()
        assertEquals(listOf("B"), titles())
    }

    @Test fun `a lost answer and then a delete leaves no event behind`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        api.loseNextAnswer = true
        sync()
        todos.delete(id)
        sync()
        assertTrue(api.events.isEmpty())
        assertTrue(rows().isEmpty())
    }

    @Test fun `an event deleted in Google Calendar comes back when its todo changes`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        api.calendars.values.single().clear()
        todos.update(id, TodoDraft(title = "B", dueDate = today))
        assertEquals(CalendarSyncResult.DONE, sync())
        assertEquals(listOf("B"), titles())
    }

    // Problems

    @Test fun `an expired token is replaced once`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        access.answer = AccessResult.Granted("expired")
        access.afterForget = AccessResult.Granted("good")
        assertEquals(CalendarSyncResult.DONE, sync())
        assertEquals(listOf("expired"), access.forgotten)
        assertEquals(listOf("A"), titles())
    }

    @Test fun `missing permission stops until the user reconnects, then goes on in the same calendar`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        val consent = PendingIntent.getActivity(
            RuntimeEnvironment.getApplication(), 0, Intent(), PendingIntent.FLAG_IMMUTABLE,
        )
        access.answer = AccessResult.NeedsConsent(consent)
        assertEquals(CalendarSyncResult.STOPPED, sync())
        assertEquals(CalendarProblem.PERMISSION, link().problem)

        access.answer = AccessResult.Granted("good")
        connect()
        assertNull(link().problem)
        sync()
        assertEquals(1, api.calendars.size)
        assertEquals(listOf("A"), titles())
    }

    @Test fun `a calendar deleted in Google Calendar stops the sync, and reconnecting makes a new one`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        api.calendars.clear()
        todos.create(TodoDraft(title = "B", dueDate = today))
        assertEquals(CalendarSyncResult.STOPPED, sync())
        assertEquals(CalendarProblem.CALENDAR_DELETED, link().problem)

        connect()
        sync()
        assertEquals(listOf("A", "B"), titles())
    }

    @Test fun `too many requests is tried again, a refusal is not`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        api.failWith = CalendarApiException(429, "rateLimitExceeded")
        assertEquals(CalendarSyncResult.RETRY, sync())
        api.failWith = CalendarApiException(403, "accessNotConfigured")
        assertEquals(CalendarSyncResult.STOPPED, sync())
        assertEquals(CalendarProblem.FAILED, link().problem)
        api.failWith = null
        sync()
        assertNull(link().problem)
    }

    // Disconnect (G06)

    @Test fun `disconnecting keeps the calendar, and reconnecting goes on with it`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        assertTrue(repository.disconnect(deleteCalendar = false))
        assertFalse(link().enabled)
        assertEquals(listOf("good"), api.revoked)
        todos.delete(id)
        sync()
        assertEquals(listOf("A"), titles())

        connect()
        sync()
        assertEquals(1, api.calendars.size)
        assertTrue(api.events.isEmpty())
    }

    @Test fun `disconnecting can delete the calendar`() = runBlocking {
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        assertTrue(repository.disconnect(deleteCalendar = true))
        assertTrue(api.calendars.isEmpty())
        assertTrue(rows().isEmpty())
        assertEquals(CalendarLink(), link())
    }

    @Test fun `when the calendar can't be deleted the connection stays`() = runBlocking {
        connect()
        api.offline = true
        assertFalse(repository.disconnect(deleteCalendar = true))
        assertTrue(link().enabled)
        assertEquals("calendar1", link().calendarId)
    }

    @Test fun `Google refusing a new calendar, or cancelling, leaves things as they were`() = runBlocking {
        api.failWith = CalendarApiException(403, "forbidden")
        assertFalse(repository.connect(AccessResult.Granted("good"), "Todo App"))
        api.failWith = null
        connect()
        todos.create(TodoDraft(title = "A", dueDate = today))
        for (answer in listOf(AccessResult.Cancelled, AccessResult.Failed)) {
            access.answer = answer
            assertEquals(CalendarSyncResult.RETRY, sync())
            assertEquals(CalendarProblem.FAILED, link().problem)
        }
        access.answer = AccessResult.Granted("good")
        assertEquals(CalendarSyncResult.DONE, sync())
        assertEquals(null, link().problem)
    }

    @Test fun `disconnecting when the calendar is already gone, and when the permission cannot be given back`() = runBlocking {
        connect()
        api.calendars.clear()
        assertTrue(repository.disconnect(deleteCalendar = true))
        assertEquals(CalendarLink(), link())
        connect()
        api.offline = true
        assertTrue(repository.disconnect(deleteCalendar = false))
        assertFalse(link().enabled)
        api.offline = false
        connect()
        api.failWith = CalendarApiException(400, "invalid_token")
        assertTrue(repository.disconnect(deleteCalendar = false))
        assertFalse(link().enabled)
    }

    @Test fun `an event Google refuses to delete is tried again`() = runBlocking {
        connect()
        val id = todos.create(TodoDraft(title = "A", dueDate = today))
        sync()
        todos.delete(id)
        api.failWith = CalendarApiException(503, "backendError")
        assertEquals(CalendarSyncResult.RETRY, sync())
        assertEquals(1, rows().size)
        api.failWith = null
        assertEquals(CalendarSyncResult.DONE, sync())
        assertTrue(rows().isEmpty())
    }
}
