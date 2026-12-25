package com.scamchickenwings.todoapp.data.calendar

import com.scamchickenwings.todoapp.domain.model.CalendarEvent
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarJsonTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val newYearsEve = LocalDate.of(2026, 12, 31)
    private val quiet = """"reminders":{"useDefault":false},"transparency":"transparent","status":"confirmed"}"""

    @Test fun `a date alone is an all-day event that ends the next day`() {
        assertEquals(
            """{"summary":"Học","start":{"date":"2026-12-31"},"end":{"date":"2027-01-01"},$quiet""",
            CalendarEvent("Học", newYearsEve, null).toJson(zone),
        )
    }

    @Test fun `a time without an end gets no made-up length`() {
        assertEquals(
            """{"summary":"Call","start":{"dateTime":"2026-12-31T23:45:00","timeZone":"Asia/Ho_Chi_Minh"},""" +
                """"end":{"dateTime":"2026-12-31T23:45:00","timeZone":"Asia/Ho_Chi_Minh"},$quiet""",
            CalendarEvent("Call", newYearsEve, LocalTime.of(23, 45)).toJson(zone),
        )
    }

    @Test fun `an end time ends the event`() {
        assertEquals(
            """{"summary":"Call","start":{"dateTime":"2026-12-31T14:00:00","timeZone":"Asia/Ho_Chi_Minh"},""" +
                """"end":{"dateTime":"2026-12-31T15:30:00","timeZone":"Asia/Ho_Chi_Minh"},$quiet""",
            CalendarEvent("Call", newYearsEve, LocalTime.of(14, 0), LocalTime.of(15, 30)).toJson(zone),
        )
    }

    @Test fun `the reason comes out of Google's error body`() {
        assertEquals("rateLimitExceeded", errorReason("""{"error":{"errors":[{"reason":"rateLimitExceeded"}],"code":403}}"""))
        assertNull(errorReason(""))
        assertNull(errorReason("<html>Bad gateway</html>"))
        assertNull(errorReason("""{"error":"invalid_token"}"""))
    }

    @Test fun `a 403 can mean slow down, no permission or a refusal`() {
        assertTrue(CalendarApiException(403, "userRateLimitExceeded").isTemporary)
        assertTrue(CalendarApiException(403, "insufficientPermissions").isUnauthorized)
        val refused = CalendarApiException(403, "accessNotConfigured")
        assertFalse(refused.isTemporary || refused.isUnauthorized)
    }
}
