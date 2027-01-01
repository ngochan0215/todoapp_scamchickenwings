package com.scamchickenwings.todoapp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
    // In memory: on Windows a file DataStore fails to replace its file between quick writes.
    private val dataStore = InMemoryDataStore()
    private var refreshes = 0
    private val repository = SettingsRepository(SettingsDataStore(dataStore)) { refreshes++ }

    @Test
    fun `nothing saved gives the defaults`() = runBlocking {
        assertEquals(Settings(), repository.settings.first())
        assertEquals(DayOfWeek.MONDAY, repository.weekStartDay.first())
    }

    @Test
    fun `saved values come back`() = runBlocking {
        repository.setWeekStartDay(DayOfWeek.SUNDAY)
        repository.setThemeMode(ThemeMode.DARK)
        repository.setStyle(AppStyle.TET)
        repository.setDefaultRemindTime(LocalTime.of(7, 30))
        repository.setNotificationsEnabled(false)

        val settings = repository.settings.first()
        assertEquals(DayOfWeek.SUNDAY, settings.weekStartDay)
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(AppStyle.TET, settings.style)
        assertEquals(LocalTime.of(7, 30), settings.defaultRemindTime)
        assertEquals(false, settings.notificationsEnabled)
        assertEquals(DayOfWeek.SUNDAY, repository.weekStartDay.first())
    }

    @Test
    fun `the master switch refreshes every alarm`() = runBlocking {
        repository.setNotificationsEnabled(false)
        assertEquals(1, refreshes)
        // Once before turning on, for what passed meanwhile, and once after.
        repository.setNotificationsEnabled(true)
        assertEquals(3, refreshes)
    }

    @Test
    fun `clearing the remind time removes it`() = runBlocking {
        repository.setDefaultRemindTime(LocalTime.of(7, 30))
        repository.setDefaultRemindTime(null)
        assertEquals(null, repository.settings.first().defaultRemindTime)
    }

    @Test
    fun `corrupt values fall back to the defaults`() = runBlocking {
        dataStore.edit {
            it[intPreferencesKey("week_start_day")] = 9
            it[stringPreferencesKey("theme_mode")] = "PURPLE"
            it[stringPreferencesKey("default_remind_time")] = "not a time"
        }
        val settings = repository.settings.first()
        assertEquals(DayOfWeek.MONDAY, settings.weekStartDay)
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(AppStyle.BASIC, settings.style)
        assertEquals(null, settings.defaultRemindTime)
    }
}

/** A DataStore kept in memory, with the same one-writer-at-a-time updates as the real one. */
internal class InMemoryDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val lock = Mutex()

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        lock.withLock { transform(state.value).also { state.value = it } }
}
