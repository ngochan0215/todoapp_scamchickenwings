package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.reminder.ReminderSync
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The user's settings (section 5), for ViewModels: they never read DataStore directly. Missing or
 * corrupt values come back as the defaults in [Settings].
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val store: SettingsDataStore,
    private val reminders: ReminderSync,
) {
    val settings: Flow<Settings> = store.settings

    /** The first day of every week the app shows (E01, E04, E06); Monday unless the user changes it. */
    val weekStartDay: Flow<DayOfWeek> = settings.map { it.weekStartDay }.distinctUntilChanged()

    /** F10: what TodoTheme follows; SYSTEM until the user picks Light or Dark. */
    val themeMode: Flow<ThemeMode> = settings.map { it.themeMode }.distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) = store.setThemeMode(mode)

    suspend fun setWeekStartDay(day: DayOfWeek) = store.setWeekStartDay(day)

    suspend fun setDefaultRemindTime(time: LocalTime?) = store.setDefaultRemindTime(time)

    /** The master switch (D05): off cancels every alarm, on sets again those still ahead. */
    suspend fun setNotificationsEnabled(enabled: Boolean) {
        // Still off here: a snooze that passed meanwhile is dropped, so turning on does not show it late.
        if (enabled) reminders.refreshAll()
        store.setNotificationsEnabled(enabled)
        reminders.refreshAll()
    }

    suspend fun setDemoDataLoaded(loaded: Boolean) = store.setDemoDataLoaded(loaded)

    suspend fun setLastReconcileDate(date: LocalDate) = store.setLastReconcileDate(date)

    /** G01: the evening tear-off is offered until this is today. */
    val lastTornDate: Flow<LocalDate?> = settings.map { it.lastTornDate }.distinctUntilChanged()

    suspend fun setLastTornDate(date: LocalDate?) = store.setLastTornDate(date)

    suspend fun setLastExport(atMillis: Long, format: ExportFormat) = store.setLastExport(atMillis, format)
}
