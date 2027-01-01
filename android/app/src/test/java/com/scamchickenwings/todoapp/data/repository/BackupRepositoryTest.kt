package com.scamchickenwings.todoapp.data.repository

import android.net.Uri
import androidx.room.Room
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarAccess
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.calendar.FakeGoogleCalendarApi
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.calendar.AccessResult
import com.scamchickenwings.todoapp.data.demo.DemoContent
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupException
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.domain.model.FocusTarget
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.domain.stats.HabitHistory
import com.scamchickenwings.todoapp.domain.stats.StreakCalculator
import com.scamchickenwings.todoapp.reminder.FakeFocus
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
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

/** Export and import (F08, F13), demo data (F09) and delete all (P10): what works on all data at once. */
@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    // Monday 14 December 2026, 9:00
    private val monday = LocalDate.of(2026, 12, 14)
    private val clock = Clock.fixed(Instant.parse("2026-12-14T02:00:00Z"), ZoneOffset.ofHours(7))
    private val context = RuntimeEnvironment.getApplication()

    private lateinit var db: AppDatabase
    private lateinit var reminders: FakeReminders
    private lateinit var todos: TodoRepository
    private lateinit var habits: HabitRepository
    private lateinit var focus: FakeFocus
    private lateinit var categories: CategoryRepository
    private lateinit var calendar: CalendarRepository
    private lateinit var backup: BackupRepository
    private lateinit var userData: UserDataRepository
    private val calendarSync = FakeCalendarSyncScheduler()
    private val google = FakeGoogleCalendarApi()
    private val store get() = reminders.settings

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(CheckConstraints).build()
        reminders = FakeReminders(db, clock)
        todos = TodoRepository(db, clock, reminders.repository, calendarSync)
        habits = HabitRepository(db, TodayProvider(clock), clock, reminders.repository, calendarSync)
        focus = FakeFocus(store, habits, clock)
        categories = CategoryRepository(db, clock)
        calendar = CalendarRepository(db, store, FakeCalendarAccess(), google, calendarSync, TodayProvider(clock), clock)
        backup = BackupRepository(context, db, store, reminders.repository, calendarSync, focus.repository, clock)
        userData = UserDataRepository(db, store, reminders.repository, calendar, calendarSync, DemoContent(context), focus.repository, LanguageRepository(context), clock)
    }

    @After fun tearDown() = db.close()

    private suspend fun fill() {
        val trip = categories.create("Đi Phú Quốc", "star")
        habits.create(
            HabitDraft(
                name = "Read", description = "", icon = "star", color = "#FF5C93", daysMask = 127, startDate = monday,
                reminder = HabitReminder(LocalTime.of(21, 0)),
            ),
        )
        todos.create(
            TodoDraft(
                title = "Mua vé, \"tàu\"", description = "=1+1", dueDate = monday.plusDays(1), categoryId = trip,
                repeatDaysMask = 3, reminder = TodoReminder(monday.plusDays(1).atTime(8, 0)),
            ),
        )
        habits.checkIn(db.habitDao().getAll().single().id, monday)
        store.setThemeMode(ThemeMode.DARK)
        store.setStyle(AppStyle.SEN)
        store.setWeekStartDay(DayOfWeek.SUNDAY)
    }

    private suspend fun json() = ByteArrayOutputStream().also { backup.write(it, ExportFormat.JSON) }.toString("UTF-8")

    private suspend fun everything() = listOf(
        db.habitDao().getAll(), db.habitScheduleDao().getAll(), db.habitLogDao().getAll(), db.categoryDao().getAll(),
        db.todoDao().getAll(), db.reminderDao().getAll(),
    )

    private suspend fun assertRejected(error: BackupError, text: String) {
        val before = everything()
        val alarms = reminders.alarms.toMap()
        try {
            backup.restore(backup.read(text.encodeToByteArray()))
            fail("expected BackupException")
        } catch (e: BackupException) {
            assertEquals(error, e.error)
        }
        assertEquals("nothing changed", before, everything())
        assertEquals(alarms, reminders.alarms)
    }

    @Test fun `a restored backup brings back every row, the settings and the alarms`() = runBlocking {
        fill()
        val saved = everything()
        val alarms = reminders.alarms.toMap()
        val text = json()
        assertEquals(2, alarms.size)

        assertTrue(userData.deleteAll(deleteCalendar = false))
        val other = todos.create(TodoDraft(title = "Other", reminder = TodoReminder(monday.atTime(12, 0))))
        backup.restore(backup.read(text.encodeToByteArray()))

        assertEquals(saved, everything())
        assertEquals("the replaced todo's alarm is gone", alarms, reminders.alarms)
        assertTrue(todos.observeTodo(other).first()?.title != "Other")
        assertEquals(listOf("Mua vé, \"tàu\""), todos.search("mua ve").first().map { it.title })
        val settings = store.settings.first()
        assertEquals(ThemeMode.DARK to DayOfWeek.SUNDAY, settings.themeMode to settings.weekStartDay)
        assertEquals(AppStyle.SEN, settings.style)
    }

    @Test fun `the summary says what is in the file`() = runBlocking {
        fill()
        val summary = backup.read(json().encodeToByteArray()).summary
        assertEquals(listOf(1, 1, 1), listOf(summary.habits, summary.todos, summary.categories))
        assertEquals(clock.instant(), summary.exportedAt)
    }

    @Test fun `a file that is no backup, or from a newer version, is refused`() = runBlocking {
        fill()
        assertRejected(BackupError.NOT_A_BACKUP, "hello")
        assertRejected(BackupError.NOT_A_BACKUP, "")
        assertRejected(BackupError.NOT_A_BACKUP, "[1, 2]")
        assertRejected(BackupError.NOT_A_BACKUP, """{"schema_version": 4, "tables": {}}""")
        val text = json()
        assertRejected(BackupError.NEWER_VERSION, text.replace("\"schema_version\": ${AppDatabase.VERSION}", "\"schema_version\": 99"))
    }

    @Test fun `a damaged backup changes nothing`() = runBlocking {
        fill()
        val text = json()
        fun broken(old: String, new: String) = text.replace(old, new).also { assertTrue("$old is in the file", it != text) }
        assertRejected(BackupError.DAMAGED, text.dropLast(200))
        assertRejected(BackupError.DAMAGED, broken("\"2026-12-15\"", "\"15/12/2026\""))
        assertRejected(BackupError.DAMAGED, broken("\"priority\": 1", "\"priority\": 7"))
        assertRejected(BackupError.DAMAGED, broken("\"priority\": 1", "\"priority\": \"high\""))
        assertRejected(BackupError.DAMAGED, broken("\"category_id\": 1", "\"category_id\": 42"))
        assertRejected(BackupError.DAMAGED, broken("\"habit_schedules\"", "\"something_else\""))
        assertRejected(BackupError.DAMAGED, broken("\"name\": \"Read\"", "\"name\": null"))
    }

    @Test fun `a backup from before categories still loads`() = runBlocking {
        val old = """{"app":"todoapp","schema_version":2,"exported_at":"2026-12-01T00:00:00Z","tables":{"todos":[
            {"id":5,"title":"Old one","created_at":1,"updated_at":1}]}}"""
        backup.restore(backup.read(old.encodeToByteArray()))
        val todo = db.todoDao().getAll().single()
        assertEquals("Old one", todo.title)
        assertEquals("the default priority", 1, todo.priority)
        assertNull(todo.categoryId)
    }

    @Test fun `export writes to the chosen file and remembers when`() = runBlocking {
        fill()
        val file = File.createTempFile("backup", ".json", context.cacheDir)
        backup.export(Uri.fromFile(file), ExportFormat.JSON)
        assertEquals(1, backup.open(Uri.fromFile(file)).summary.todos)
        val settings = store.settings.first()
        assertEquals(clock.millis() to ExportFormat.JSON, settings.lastExportAt to settings.lastExportFormat)
        try {
            backup.open(Uri.fromFile(File(context.cacheDir, "missing.json")))
            fail("expected BackupException")
        } catch (e: BackupException) {
            assertEquals(BackupError.FILE_ACCESS, e.error)
        }
    }

    @Test fun `CSV has one file per table, with quotes and formulas made safe`() = runBlocking {
        fill()
        val bytes = ByteArrayOutputStream().also { backup.write(it, ExportFormat.CSV) }.toByteArray()
        val files = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().decodeToString() }
        }
        assertEquals(
            setOf("habits.csv", "habit_schedules.csv", "habit_logs.csv", "habit_breaks.csv", "categories.csv", "todos.csv", "reminders.csv"),
            files.keys,
        )
        val todoFile = files.getValue("todos.csv")
        assertTrue(todoFile.startsWith("\uFEFFid,title,"))
        assertTrue(todoFile, "\"Mua vé, \"\"tàu\"\"\",'=1+1," in todoFile)
        assertFalse("title_search" in todoFile)
    }

    // F09

    @Test fun `demo data has a month of history, streaks and overdue todos, next to the user's own`() = runBlocking {
        todos.create(TodoDraft(title = "Mine"))
        userData.loadDemoData()

        val list = habits.observeHabits().first()
        assertEquals(5, list.size)
        assertTrue(list.all { it.startDate <= monday.minusDays(30) })
        val logs = db.habitLogDao().getAll()
        assertTrue("today is left open", logs.all { it.logDate < monday })
        val schedules = habits.observeSchedules().first()
        val read = list.first()
        val history = HabitHistory(
            read.startDate,
            schedules.filter { it.habitId == read.id },
            habits.observeLogsBetween(read.startDate, monday).first().filter { it.habitId == read.id },
        )
        val streak = StreakCalculator.current(history, monday)
        assertEquals(12, streak)
        val open = todos.observeDueBy(monday).first()
        assertEquals(2, open.count { it.isOverdue(monday, LocalTime.of(9, 0)) })
        assertTrue(todos.observeTodos().first().any { it.title == "Mine" })
        assertTrue(store.settings.first().demoDataLoaded)
        assertEquals("the reminder is set", 1, reminders.alarms.size)

        userData.loadDemoData()
        assertEquals("categories are not doubled", 2, categories.observeCategories().first().size)
    }

    // P10

    @Test fun `delete all leaves no rows, alarms or settings`() = runBlocking {
        fill()
        assertTrue(userData.deleteAll(deleteCalendar = false))
        assertTrue(everything().all { it.isEmpty() })
        assertTrue(reminders.alarms.isEmpty())
        assertEquals(Settings(), store.settings.first())
    }

    @Test fun `delete all takes the Google calendar only when asked, and stops when it can't`() = runBlocking {
        assertTrue(calendar.connect(AccessResult.Granted("good"), "Todo App"))
        fill()
        google.offline = true
        assertFalse(userData.deleteAll(deleteCalendar = true))
        assertEquals(1, db.todoDao().getAll().size)

        google.offline = false
        assertTrue(userData.deleteAll(deleteCalendar = true))
        assertTrue(google.calendars.isEmpty())
        assertFalse(store.calendarLink.first().enabled)
        assertTrue(db.todoDao().getAll().isEmpty())
    }

    @Test fun `a restore knows whether the backup held demo data`() = runBlocking {
        val without = json()
        userData.loadDemoData()
        val with = json()
        backup.restore(backup.read(without.encodeToByteArray()))
        assertEquals(false, store.settings.first().demoDataLoaded)
        backup.restore(backup.read(with.encodeToByteArray()))
        assertEquals(true, store.settings.first().demoDataLoaded)
    }

    @Test fun `a break and a habit's time come back, and a running timer does not`() = runBlocking {
        val breaks = HabitBreakRepository(db, TodayProvider(clock), clock, reminders.repository, calendarSync)
        val id = habits.create(
            HabitDraft(
                name = "Gym", icon = "star", color = "#FF5C93", startDate = monday,
                startTime = LocalTime.of(18, 0), endTime = LocalTime.of(19, 0),
            ),
        )
        breaks.save(HabitBreak(monday, monday.plusDays(3)))
        val file = backup.read(json().encodeToByteArray())
        habits.delete(id)
        breaks.end()
        focus.repository.start(FocusTarget(FocusTarget.Kind.HABIT, id, "Gym"), 25)

        backup.restore(file)

        assertEquals(LocalTime.of(18, 0) to LocalTime.of(19, 0), habits.observeHabit(id).first()!!.let { it.startTime to it.endTime })
        assertEquals(HabitBreak(monday, monday.plusDays(3)), breaks.observeOpen(monday).first())
        assertNull(focus.repository.session.first())
        assertNull(focus.alarmAt)
    }
}
