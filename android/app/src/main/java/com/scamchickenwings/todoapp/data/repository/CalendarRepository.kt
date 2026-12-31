package com.scamchickenwings.todoapp.data.repository

import android.content.Intent
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.calendar.AccessResult
import com.scamchickenwings.todoapp.data.calendar.CalendarAccess
import com.scamchickenwings.todoapp.data.calendar.CalendarApiException
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.calendar.GoogleCalendarApi
import com.scamchickenwings.todoapp.data.calendar.toJson
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.CalendarLink
import com.scamchickenwings.todoapp.domain.model.CalendarProblem
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.domain.model.HabitSeries
import com.scamchickenwings.todoapp.domain.model.startsInCalendar
import com.scamchickenwings.todoapp.domain.model.toCalendarEvent
import java.io.IOException
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class CalendarSyncResult { DONE, RETRY, STOPPED }

/**
 * Shows todos, and habits with a time if the user wants (G08), in a separate Google calendar (G06, G07). One way only: nothing is read back, so edits
 * made in Google Calendar may be overwritten.
 */
@Singleton
class CalendarRepository @Inject constructor(
    private val db: AppDatabase,
    private val store: SettingsDataStore,
    private val access: CalendarAccess,
    private val api: GoogleCalendarApi,
    private val scheduler: CalendarSyncScheduler,
    private val todayProvider: TodayProvider,
    private val clock: Clock,
) {
    private val eventDao = db.calendarEventDao()

    // A replaced sync may still be waiting for Google when the next one starts
    private val mutex = Mutex()

    val status: Flow<CalendarStatus> =
        combine(store.calendarLink, scheduler.observeActivity(), store.calendarHabits) { link, activity, habits ->
            if (link.enabled) {
                CalendarStatus.Connected(activity, link.problem, link.lastSyncedAt, habits)
            } else {
                CalendarStatus.NotConnected
            }
        }

    suspend fun requestAccess(): AccessResult = access.request()

    fun readConsent(data: Intent?): AccessResult = access.readConsent(data)

    /**
     * G06, once access is [granted]: uses the calendar of an earlier connection if it is still there,
     * else makes one named [calendarName]. Then sends the todos in the background. Returns false when
     * Google could not be reached or refused.
     */
    suspend fun connect(granted: AccessResult.Granted, calendarName: String): Boolean = mutex.withLock {
        val previous = store.calendarLink.first().calendarId
        val calendarId = try {
            withToken(granted.token) { token ->
                previous?.takeIf { api.calendarExists(token, it) } ?: api.createCalendar(token, calendarName, clock.zone)
            }
        } catch (e: CalendarApiException) {
            return@withLock false
        } catch (e: IOException) {
            return@withLock false
        }
        // The events went with the old calendar, or belong to another account
        if (calendarId != previous) eventDao.deleteAll()
        store.setCalendarLink(CalendarLink(enabled = true, calendarId = calendarId))
        scheduler.requestSync()
        true
    }

    /**
     * Stops sending todos and gives the permission back. With [deleteCalendar] the calendar goes too;
     * when that fails nothing changes and this returns false. A calendar that is kept stays as it is,
     * and connecting again continues with it.
     */
    suspend fun disconnect(deleteCalendar: Boolean): Boolean {
        scheduler.cancel()
        return mutex.withLock {
            val link = store.calendarLink.first()
            if (deleteCalendar && link.calendarId != null && !tryDeleteCalendar(link.calendarId)) {
                scheduler.requestSync()
                return@withLock false
            }
            if (deleteCalendar) {
                eventDao.deleteAll()
                store.setCalendarHabits(false)
            }
            store.setCalendarLink(CalendarLink(calendarId = link.calendarId.takeUnless { deleteCalendar }))
            giveBackPermission()
            true
        }
    }

    /** G08. Off takes every habit event out of the calendar again. */
    suspend fun setHabitsShown(on: Boolean) {
        store.setCalendarHabits(on)
        scheduler.requestSync()
    }

    /** Tries again now, for the button on S17. */
    suspend fun retry() = scheduler.requestSync()

    /**
     * Compares every todo and habit with what Google last confirmed and sends the differences. Safe to stop at
     * any point and run again: the next run finds what is left.
     */
    suspend fun sync(): CalendarSyncResult = mutex.withLock {
        val link = store.calendarLink.first()
        val calendarId = link.calendarId
        if (!link.enabled || calendarId == null) return@withLock CalendarSyncResult.DONE

        try {
            val token = when (val answer = access.request()) {
                is AccessResult.Granted -> answer.token
                is AccessResult.NeedsConsent -> return@withLock stop(link, CalendarProblem.PERMISSION)
                AccessResult.Cancelled, AccessResult.Failed -> return@withLock retryLater(link)
            }
            withToken(token) {
                sendChanges(it, calendarId)
                sendHabitChanges(it, calendarId)
            }
            store.setCalendarLink(link.copy(problem = null, lastSyncedAt = clock.millis()))
            CalendarSyncResult.DONE
        } catch (e: CalendarApiException) {
            when {
                e.isUnauthorized -> stop(link, CalendarProblem.PERMISSION)
                e.isMissing -> stop(link, CalendarProblem.CALENDAR_DELETED)
                e.isTemporary -> retryLater(link)
                else -> stop(link, CalendarProblem.FAILED)
            }
        } catch (e: IOException) {
            retryLater(link)
        }
    }

    private suspend fun sendChanges(token: String, calendarId: String) {
        val today = todayProvider.today()
        val rows = eventDao.getForTodos().associateBy { it.todoId }
        val todos = db.todoDao().getAll().map { it.toModel() }

        for (todo in todos) {
            val row = rows[todo.id]
            val content = todo.toCalendarEvent()?.toJson(clock.zone)
            when {
                content == null -> if (row != null) deleteEvent(token, calendarId, row)
                row == null -> if (todo.startsInCalendar(today)) {
                    // Saved before sending: if the answer is lost, the next run knows the id to look for
                    val new = CalendarEventEntity(todoId = todo.id, googleEventId = newEventId())
                    sendEvent(token, calendarId, new.copy(id = eventDao.insert(new)), content)
                }
                row.sentContent != content -> sendEvent(token, calendarId, row, content)
            }
        }
        val todoIds = todos.mapTo(HashSet()) { it.id }
        for (row in rows.values) {
            if (row.todoId !in todoIds) deleteEvent(token, calendarId, row)
        }
    }

    /**
     * G08. What each habit's events should be is worked out and saved first, then sent, so a run that
     * stops halfway ends an old event and starts its successor in the next one.
     */
    private suspend fun sendHabitChanges(token: String, calendarId: String) {
        if (!store.calendarHabits.first()) {
            eventDao.getForHabits().forEach { deleteEvent(token, calendarId, it) }
            return
        }
        val today = todayProvider.today()
        val habits = db.habitDao().getAll().associate { it.id to it.toModel() }
        val running = eventDao.getForHabits().filter { it.untilDate == null }.associateBy { it.habitId!! }
        for (habitId in habits.keys + running.keys) {
            val row = running[habitId]
            val plan = HabitSeries.plan(row?.toSeries(), habits[habitId], today)
            if (row != null) {
                val series = plan.running
                if (series == null) deleteEvent(token, calendarId, row) else eventDao.update(row.with(series))
            }
            plan.next?.let {
                eventDao.insert(CalendarEventEntity(habitId = habitId, googleEventId = newEventId()).with(it))
            }
        }
        val breaks = db.habitBreakDao().getAll().map { it.toModel() }
        for (row in eventDao.getForHabits()) {
            val content = row.toSeries()?.toCalendarEvent(breaks)?.toJson(clock.zone) ?: continue
            if (row.sentContent != content) sendEvent(token, calendarId, row, content)
        }
    }

    private fun CalendarEventEntity.with(series: HabitSeries) = copy(
        title = series.title,
        startDate = series.start,
        untilDate = series.until,
        daysMask = series.daysMask,
        startTime = series.time,
        endTime = series.endTime,
    )

    private fun CalendarEventEntity.toSeries(): HabitSeries? {
        return HabitSeries(title ?: return null, startDate ?: return null, untilDate, daysMask ?: return null, startTime ?: return null, endTime)
    }

    private suspend fun sendEvent(token: String, calendarId: String, row: CalendarEventEntity, content: String) {
        var current = row
        val sent = if (row.sentContent == null) {
            tryInsert(token, calendarId, row, content) || tryUpdate(token, calendarId, row, content)
        } else {
            tryUpdate(token, calendarId, row, content)
        }
        if (!sent) {
            // The user deleted the event in Google Calendar. An id cannot be used twice, so take a new one.
            current = row.copy(googleEventId = newEventId(), sentContent = null)
            eventDao.update(current)
            api.insertEvent(token, calendarId, current.googleEventId, content)
        }
        eventDao.update(current.copy(sentContent = content))
    }

    /** False when an earlier run already added the event but its answer was lost. */
    private suspend fun tryInsert(token: String, calendarId: String, row: CalendarEventEntity, content: String): Boolean =
        try {
            api.insertEvent(token, calendarId, row.googleEventId, content)
            true
        } catch (e: CalendarApiException) {
            if (e.isDuplicate) false else throw e
        }

    /** False when the event is gone from Google Calendar. */
    private suspend fun tryUpdate(token: String, calendarId: String, row: CalendarEventEntity, content: String): Boolean =
        try {
            api.updateEvent(token, calendarId, row.googleEventId, content)
            true
        } catch (e: CalendarApiException) {
            if (e.isMissing) false else throw e
        }

    private suspend fun deleteEvent(token: String, calendarId: String, row: CalendarEventEntity) {
        try {
            api.deleteEvent(token, calendarId, row.googleEventId)
        } catch (e: CalendarApiException) {
            if (!e.isMissing) throw e
        }
        eventDao.deleteById(row.id)
    }

    /** Runs [block], once more with a fresh token when Google no longer accepts this one. */
    private suspend fun <T> withToken(token: String, block: suspend (String) -> T): T = try {
        block(token)
    } catch (e: CalendarApiException) {
        if (!e.isUnauthorized) throw e
        access.forget(token)
        val fresh = access.request() as? AccessResult.Granted ?: throw e
        block(fresh.token)
    }

    private suspend fun tryDeleteCalendar(calendarId: String): Boolean = try {
        val token = (access.request() as? AccessResult.Granted)?.token ?: return false
        withToken(token) { api.deleteCalendar(it, calendarId) }
        true
    } catch (e: CalendarApiException) {
        e.isMissing
    } catch (e: IOException) {
        false
    }

    /** Best effort: offline, the permission stays with Google until the user removes it there. */
    private suspend fun giveBackPermission() {
        val token = (access.request() as? AccessResult.Granted)?.token ?: return
        try {
            api.revoke(token)
        } catch (e: CalendarApiException) {
            return
        } catch (e: IOException) {
            return
        }
        access.forget(token)
    }

    private suspend fun stop(link: CalendarLink, problem: CalendarProblem): CalendarSyncResult {
        store.setCalendarLink(link.copy(problem = problem))
        return CalendarSyncResult.STOPPED
    }

    private suspend fun retryLater(link: CalendarLink): CalendarSyncResult {
        store.setCalendarLink(link.copy(problem = CalendarProblem.FAILED))
        return CalendarSyncResult.RETRY
    }

    /** Google allows a-v and 0-9; a UUID without dashes fits. */
    private fun newEventId(): String = UUID.randomUUID().toString().replace("-", "")
}
