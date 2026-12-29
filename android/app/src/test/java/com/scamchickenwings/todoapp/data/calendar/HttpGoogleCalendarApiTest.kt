package com.scamchickenwings.todoapp.data.calendar

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The requests of G06 and G07 as Google gets them, and its answers as the app reads them. */
class HttpGoogleCalendarApiTest {
    private data class Request(val method: String, val path: String, val token: String?, val type: String?, val body: String)

    private val requests = mutableListOf<Request>()
    private var status = 200
    private var answer = "{}"

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { call ->
            requests += Request(
                call.requestMethod,
                call.requestURI.rawPath,
                call.requestHeaders.getFirst("Authorization"),
                call.requestHeaders.getFirst("Content-Type"),
                call.requestBody.readBytes().decodeToString(),
            )
            val body = answer.toByteArray()
            call.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
            call.responseBody.use { it.write(body) }
        }
        start()
    }
    private val api = HttpGoogleCalendarApi { url ->
        URL("http://127.0.0.1:${server.address.port}${URL(url).path}").openConnection(Proxy.NO_PROXY) as HttpURLConnection
    }

    @After fun stop() = server.stop(0)

    @Test fun `a new calendar gives its id`() = runBlocking {
        answer = """{"id":"cal@group.calendar.google.com"}"""
        assertEquals("cal@group.calendar.google.com", api.createCalendar("t", "Việc \"A\"", ZoneId.of("Asia/Ho_Chi_Minh")))
        assertEquals(
            Request(
                "POST", "/calendar/v3/calendars", "Bearer t", "application/json; charset=utf-8",
                """{"summary":"Việc \"A\"","timeZone":"Asia/Ho_Chi_Minh"}""",
            ),
            requests.single(),
        )
    }

    @Test fun `an answer without an id counts as not reached`() = runBlocking {
        for (text in listOf("{}", "[]", "", "<html>")) {
            answer = text
            try {
                api.createCalendar("t", "A", ZoneId.of("UTC"))
                fail("accepted: $text")
            } catch (_: IOException) {
            }
        }
    }

    @Test fun `a calendar exists, is gone, or cannot be asked for`() = runBlocking {
        assertTrue(api.calendarExists("t", "a b@x"))
        assertEquals("/calendar/v3/calendars/a+b%40x", requests.single().path)
        status = 404
        assertFalse(api.calendarExists("t", "a"))
        status = 403
        answer = """{"error":{"errors":[{"reason":"rateLimitExceeded"}]}}"""
        val refused = runCatching { api.calendarExists("t", "a") }.exceptionOrNull() as CalendarApiException
        assertEquals("rateLimitExceeded", refused.reason)
        assertTrue(refused.isTemporary)
        assertFalse(refused.isUnauthorized)
    }

    @Test fun `events are added with their id, changed, and deleted`() = runBlocking {
        api.insertEvent("t", "c", "e1", """{"summary":"Họp"}""")
        api.updateEvent("t", "c", "e1", """{"summary":"B"}""")
        status = 204
        answer = ""
        api.deleteEvent("t", "c", "e1")
        api.deleteCalendar("t", "c")
        assertEquals(
            listOf(
                "POST /calendar/v3/calendars/c/events {\"summary\":\"Họp\",\"id\":\"e1\"}",
                "PUT /calendar/v3/calendars/c/events/e1 {\"summary\":\"B\"}",
                "DELETE /calendar/v3/calendars/c/events/e1 ",
                "DELETE /calendar/v3/calendars/c ",
            ),
            requests.map { "${it.method} ${it.path} ${it.body}" },
        )
    }

    @Test fun `permission is given back without the token in a header`() = runBlocking {
        api.revoke("a/b")
        assertEquals(Request("POST", "/revoke", null, "application/x-www-form-urlencoded", "token=a%2Fb"), requests.single())
    }

    @Test fun `an error without a body or a reason is still an error`() = runBlocking {
        status = 500
        for (text in listOf("", "oops", "{}", """{"error":"x"}""", """{"error":{"errors":[]}}""")) {
            answer = text
            val error = runCatching { api.deleteCalendar("t", "c") }.exceptionOrNull() as CalendarApiException
            assertEquals(500, error.status)
            assertNull(error.reason)
        }
    }
}
