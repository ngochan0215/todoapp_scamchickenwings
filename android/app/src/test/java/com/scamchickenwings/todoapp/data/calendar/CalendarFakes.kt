package com.scamchickenwings.todoapp.data.calendar

import android.content.Intent
import com.scamchickenwings.todoapp.domain.model.CalendarActivity
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeCalendarSyncScheduler : CalendarSyncScheduler {
    var requests = 0

    override suspend fun requestSync() {
        requests++
    }

    override fun cancel() = Unit

    override fun observeActivity(): Flow<CalendarActivity> = flowOf(CalendarActivity.IDLE)
}

class FakeCalendarAccess(var answer: AccessResult = AccessResult.Granted("good")) : CalendarAccess {
    val forgotten = mutableListOf<String>()

    /** Given out after a token is forgotten. */
    var afterForget: AccessResult? = null

    override suspend fun request(): AccessResult = answer

    override fun readConsent(data: Intent?): AccessResult = answer

    override suspend fun forget(token: String) {
        forgotten += token
        afterForget?.let { answer = it }
    }
}

/** Google Calendar in memory. Like the real one, it never accepts the same event id twice. */
class FakeGoogleCalendarApi : GoogleCalendarApi {
    /** Calendar id to its events (id to content). */
    val calendars = mutableMapOf<String, MutableMap<String, String>>()
    val calls = mutableListOf<String>()
    val revoked = mutableListOf<String>()
    private val usedEventIds = mutableSetOf<String>()
    private var created = 0

    var offline = false

    /** The next change reaches Google, but its answer does not reach the app. */
    var loseNextAnswer = false
    var failWith: CalendarApiException? = null

    val events get() = calendars.values.single().values.toList()

    override suspend fun createCalendar(token: String, name: String, zone: ZoneId): String = answer("create", token) {
        "calendar${++created}".also { calendars[it] = mutableMapOf() }
    }

    override suspend fun calendarExists(token: String, calendarId: String) = answer("exists", token) { calendarId in calendars }

    override suspend fun deleteCalendar(token: String, calendarId: String) = answer("deleteCalendar", token) {
        calendars.remove(calendarId) ?: throw CalendarApiException(404, "notFound")
        Unit
    }

    override suspend fun insertEvent(token: String, calendarId: String, eventId: String, content: String) =
        answer("insert", token) {
            val events = eventsOf(calendarId)
            if (!usedEventIds.add(eventId)) throw CalendarApiException(409, "duplicate")
            events[eventId] = content
        }

    override suspend fun updateEvent(token: String, calendarId: String, eventId: String, content: String) =
        answer("update", token) {
            val events = eventsOf(calendarId)
            if (eventId !in events) throw CalendarApiException(404, "notFound")
            events[eventId] = content
        }

    override suspend fun deleteEvent(token: String, calendarId: String, eventId: String) = answer("delete", token) {
        eventsOf(calendarId).remove(eventId) ?: throw CalendarApiException(410, "deleted")
        Unit
    }

    override suspend fun revoke(token: String) = answer("revoke", token) { revoked += token }

    private fun eventsOf(calendarId: String) = calendars[calendarId] ?: throw CalendarApiException(404, "notFound")

    private fun <T> answer(name: String, token: String, block: () -> T): T {
        if (offline) throw IOException("offline")
        if (token != "good") throw CalendarApiException(401, "authError")
        failWith?.let { throw it }
        calls += name
        val result = block()
        if (loseNextAnswer) {
            loseNextAnswer = false
            throw IOException("answer lost")
        }
        return result
    }
}
