package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.demo.DemoContent
import com.scamchickenwings.todoapp.data.demo.DemoData
import com.scamchickenwings.todoapp.data.export.TableRows
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What Settings does to all of the user's data at once: demo data (F09) and "Delete all data" (F10). */
@Singleton
class UserDataRepository
@Inject
constructor(
    private val db: AppDatabase,
    private val store: SettingsDataStore,
    private val reminders: ReminderRepository,
    private val calendar: CalendarRepository,
    private val calendarSync: CalendarSyncScheduler,
    private val demo: DemoContent,
    private val focus: FocusRepository,
    private val languages: LanguageRepository,
    private val clock: Clock,
) {
    /** P09: adds to what is already there. Past check-ins are written directly, because check-in is for today only. */
    suspend fun loadDemoData() = withContext(NonCancellable) {
        db.withTransaction { DemoData(db, demo, clock).insert() }
        store.setDemoDataLoaded(true)
        reminders.refreshAll()
        calendarSync.requestSync()
    }

    /**
     * P10: habits, todos, categories, reminders and settings. A connected Google calendar is
     * disconnected first, and goes too with [deleteCalendar]; when Google can't be reached for that,
     * nothing is deleted and this returns false, because the way to that calendar would be lost.
     */
    suspend fun deleteAll(deleteCalendar: Boolean): Boolean = withContext(NonCancellable) {
        if (store.calendarLink.first().enabled && !calendar.disconnect(deleteCalendar)) return@withContext false
        val old = reminders.allIds()
        db.withTransaction {
            TableRows(db).deleteAll()
            db.calendarEventDao().deleteAll()
        }
        old.forEach { reminders.cancel(it) }
        focus.clear()
        store.clear()
        languages.set(AppLanguage.SYSTEM)
        true
    }
}
