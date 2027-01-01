package com.scamchickenwings.todoapp.ui.widget

import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.InMemoryDataStore
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.reminder.FakeReminders
import com.scamchickenwings.todoapp.ui.dashboard.TileState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** F14 */
@RunWith(RobolectricTestRunner::class)
class WidgetSourceTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val clock = Clock.fixed(Instant.parse("2026-12-14T02:00:00Z"), ZoneOffset.ofHours(7))

    private lateinit var db: AppDatabase
    private lateinit var habits: HabitRepository
    private lateinit var settings: SettingsRepository
    private val languages = LanguageRepository(RuntimeEnvironment.getApplication())
    private lateinit var source: WidgetSource

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        val reminders = FakeReminders(db, clock)
        habits = HabitRepository(db, TodayProvider(clock), clock, reminders.repository, FakeCalendarSyncScheduler())
        settings = SettingsRepository(SettingsDataStore(InMemoryDataStore())) { }
        source = WidgetSource(habits, settings, languages, TodayTicker(clock) { emptyFlow() })
    }

    @After fun tearDown() = db.close()

    private suspend fun shown() = source.observe().first() as WidgetState.Loaded

    private suspend fun create(name: String, target: Int = 1) = habits.create(
        HabitDraft(name = name, icon = "star", color = "#FF5C93", startDate = monday, targetCount = target),
    )

    @Test fun `it shows today's habits in the theme and language of the app`() = runBlocking {
        create("Read")
        settings.setThemeMode(ThemeMode.DARK)
        languages.set(AppLanguage.VIETNAMESE)
        val state = shown()
        assertEquals(monday, state.date)
        assertEquals(ThemeMode.DARK, state.theme)
        assertEquals(AppLanguage.VIETNAMESE, state.language)
        assertEquals(listOf("Read" to TileState.Due), state.habits.map { it.habit.name to it.state })
    }

    @Test fun `a tap checks in up to the target, and a tap on a done one takes one back`() = runBlocking {
        val id = create("Water", target = 2)
        source.toggle(id, monday, done = false)
        assertEquals(TileState.Partial, shown().habits.single().state)
        source.toggle(id, monday, done = false)
        assertEquals(TileState.Done, shown().habits.single().state)
        source.toggle(id, monday, done = true)
        assertEquals(1, shown().habits.single().count)
    }

    @Test fun `a widget still showing yesterday, or a deleted habit, changes nothing`() = runBlocking {
        val id = create("Read")
        source.toggle(id, monday.minusDays(1), done = false)
        source.toggle(99, monday, done = false)
        assertEquals(TileState.Due, shown().habits.single().state)
    }

    @Test fun `a database error shows as failed, and a tap then changes nothing`() = runBlocking {
        val id = create("Read")
        db.openHelper.writableDatabase.run {
            execSQL("PRAGMA legacy_alter_table = ON")
            execSQL("ALTER TABLE habit_logs RENAME TO gone")
        }
        assertEquals(WidgetState.Failed, source.observe().first())
        source.toggle(id, monday, done = false)
    }
}
