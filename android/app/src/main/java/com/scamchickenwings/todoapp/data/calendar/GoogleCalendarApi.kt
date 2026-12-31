package com.scamchickenwings.todoapp.data.calendar

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.CalendarEvent
import com.scamchickenwings.todoapp.domain.model.CalendarRepeat
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Google answered with an error. [reason] is Google's own word for it, such as "rateLimitExceeded". */
class CalendarApiException(val status: Int, val reason: String?) : Exception("Google Calendar: HTTP $status $reason") {
    val isUnauthorized get() = status == 401 || (status == 403 && reason in NO_PERMISSION)
    val isMissing get() = status == 404 || status == 410
    val isDuplicate get() = status == 409
    val isTemporary get() = status == 429 || status >= 500 || (status == 403 && reason in RATE_LIMITS)

    private companion object {
        val RATE_LIMITS = setOf("rateLimitExceeded", "userRateLimitExceeded", "quotaExceeded")
        val NO_PERMISSION = setOf("insufficientPermissions", "ACCESS_TOKEN_SCOPE_INSUFFICIENT")
    }
}

/**
 * The few Google Calendar v3 calls the app needs. Each throws [CalendarApiException] when Google
 * refuses and IOException when it cannot be reached.
 */
interface GoogleCalendarApi {
    /** Returns the new calendar's id. */
    suspend fun createCalendar(token: String, name: String, zone: ZoneId): String
    suspend fun calendarExists(token: String, calendarId: String): Boolean
    suspend fun deleteCalendar(token: String, calendarId: String)
    suspend fun insertEvent(token: String, calendarId: String, eventId: String, content: String)
    suspend fun updateEvent(token: String, calendarId: String, eventId: String, content: String)
    suspend fun deleteEvent(token: String, calendarId: String, eventId: String)

    /** Takes back the permission the user gave. */
    suspend fun revoke(token: String)
}

class HttpGoogleCalendarApi internal constructor(
    /** Replaced in tests, which have their own server. */
    private val open: (url: String) -> HttpURLConnection,
) : GoogleCalendarApi {
    @Inject constructor() : this({ URL(it).openConnection() as HttpURLConnection })

    override suspend fun createCalendar(token: String, name: String, zone: ZoneId): String {
        val body = buildJsonObject {
            put("summary", name)
            put("timeZone", zone.id)
        }
        val answer = call("POST", CALENDARS, token, body.toString())
        return parseObject(answer)?.get("id")?.jsonPrimitive?.content ?: throw IOException("Calendar without an id")
    }

    override suspend fun calendarExists(token: String, calendarId: String): Boolean = try {
        call("GET", calendar(calendarId), token)
        true
    } catch (e: CalendarApiException) {
        if (e.isMissing) false else throw e
    }

    override suspend fun deleteCalendar(token: String, calendarId: String) {
        call("DELETE", calendar(calendarId), token)
    }

    override suspend fun insertEvent(token: String, calendarId: String, eventId: String, content: String) {
        val body = JsonObject(Json.parseToJsonElement(content).jsonObject + ("id" to JsonPrimitive(eventId)))
        call("POST", "${calendar(calendarId)}/events", token, body.toString())
    }

    override suspend fun updateEvent(token: String, calendarId: String, eventId: String, content: String) {
        call("PUT", "${calendar(calendarId)}/events/$eventId", token, content)
    }

    override suspend fun deleteEvent(token: String, calendarId: String, eventId: String) {
        call("DELETE", "${calendar(calendarId)}/events/$eventId", token)
    }

    override suspend fun revoke(token: String) {
        call("POST", REVOKE, token = null, body = "token=${encode(token)}", contentType = "application/x-www-form-urlencoded")
    }

    private suspend fun call(
        method: String,
        url: String,
        token: String?,
        body: String? = null,
        contentType: String = "application/json; charset=utf-8",
    ): String = withContext(Dispatchers.IO) {
        val connection = open(url)
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val error = connection.errorStream?.use { it.readBytes().decodeToString() }.orEmpty()
                throw CalendarApiException(status, errorReason(error))
            }
            connection.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            connection.disconnect()
        }
    }

    private fun calendar(id: String) = "$CALENDARS/${encode(id)}"

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")

    private companion object {
        const val CALENDARS = "https://www.googleapis.com/calendar/v3/calendars"
        const val REVOKE = "https://oauth2.googleapis.com/revoke"
        const val TIMEOUT_MS = 20_000
    }
}

private val LocalDateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

/**
 * The event as Google Calendar wants it. No alerts, because the app reminds by itself, and "free", so a
 * deadline does not block the user's time. The text is also what calendar_events compares, so the same
 * event must always give the same text.
 */
internal fun CalendarEvent.toJson(zone: ZoneId): String = buildJsonObject {
    put("summary", title)
    if (time == null) {
        // The end date is exclusive
        putJsonObject("start") { put("date", date.toString()) }
        putJsonObject("end") { put("date", date.plusDays(1).toString()) }
    } else {
        putJsonObject("start") {
            put("dateTime", date.atTime(time).format(LocalDateTimeFormat))
            put("timeZone", zone.id)
        }
        putJsonObject("end") {
            put("dateTime", date.atTime(endTime ?: time).format(LocalDateTimeFormat))
            put("timeZone", zone.id)
        }
    }
    repeat?.let { put("recurrence", JsonArray(it.toRules(time, zone).map(::JsonPrimitive))) }
    putJsonObject("reminders") { put("useDefault", false) }
    put("transparency", "transparent")
    put("status", "confirmed")
}.toString()

/** RFC 5545 lines. UNTIL has to be in UTC, and EXDATE must name the exact start of each day left out. */
private fun CalendarRepeat.toRules(time: LocalTime?, zone: ZoneId): List<String> = buildList {
    val days = DaysMask.toDays(daysMask).joinToString(",") { it.name.take(2) }
    val end = until?.let {
        ";UNTIL=" + it.atTime(LAST_SECOND).atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(UntilFormat)
    }.orEmpty()
    add("RRULE:FREQ=WEEKLY;BYDAY=$days$end")
    if (except.isNotEmpty() && time != null) {
        add("EXDATE;TZID=${zone.id}:" + except.joinToString(",") { it.atTime(time).format(ExceptFormat) })
    }
}

private val LAST_SECOND = LocalTime.of(23, 59, 59)
private val UntilFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
private val ExceptFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

/** `error.errors[0].reason` of a Google error body, or null when it has another shape. */
internal fun errorReason(body: String): String? = try {
    parseObject(body)?.get("error")?.jsonObject?.get("errors")?.jsonArray?.firstOrNull()
        ?.jsonObject?.get("reason")?.jsonPrimitive?.content
} catch (e: IllegalArgumentException) {
    null
}

private fun parseObject(text: String): JsonObject? = try {
    Json.parseToJsonElement(text) as? JsonObject
} catch (e: SerializationException) {
    null
}
