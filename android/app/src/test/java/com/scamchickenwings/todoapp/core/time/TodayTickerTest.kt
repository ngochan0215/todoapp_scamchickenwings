package com.scamchickenwings.todoapp.core.time

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayTickerTest {
    private val hanoi = ZoneId.of("Asia/Ho_Chi_Minh")

    /** A clock the test moves by hand. */
    private class MovableClock(var now: ZonedDateTime) : Clock() {
        override fun getZone(): ZoneId = now.zone
        override fun withZone(zone: ZoneId): Clock = MovableClock(now.withZoneSameInstant(zone))
        override fun instant(): Instant = now.toInstant()
    }

    private fun at(text: String, zone: ZoneId = hanoi) = LocalDateTime.parse(text).atZone(zone)

    @Test
    fun `waits until the next midnight`() {
        assertEquals(10 * 60_000L, millisUntilNextDay(at("2026-12-14T23:50")))
        assertEquals(24 * 3_600_000L, millisUntilNextDay(at("2026-12-14T00:00")))
    }

    @Test
    fun `waits until the next minute`() {
        assertEquals(60_000L, millisUntilNextMinute(at("2026-12-14T14:00")))
        assertEquals(500L, millisUntilNextMinute(at("2026-12-14T14:00:59.500")))
    }

    @Test
    fun `now is emitted to the minute and again after a clock change`() = runBlocking {
        val clock = MovableClock(at("2026-12-14T13:59:30"))
        val changes = MutableSharedFlow<Unit>()
        val ticker = TodayTicker(clock) { changes }

        val times = mutableListOf<LocalDateTime>()
        val job = launch { ticker.observeNow().collect { times += it } }
        yieldUntil { times.size == 1 && changes.subscriptionCount.value > 0 }

        clock.now = at("2026-12-14T14:05:10")
        changes.emit(Unit)
        yieldUntil { times.size == 2 }
        job.cancel()

        assertEquals(listOf(LocalDateTime.parse("2026-12-14T13:59"), LocalDateTime.parse("2026-12-14T14:05")), times)
    }

    @Test
    fun `a day shortened by a daylight-saving jump still ends at its midnight`() {
        // New York moves from 02:00 to 03:00 on 8 March 2026, so that day has 23 hours.
        val newYork = ZoneId.of("America/New_York")
        assertEquals(23 * 3_600_000L, millisUntilNextDay(at("2026-03-08T00:00", newYork)))
    }

    @Test
    fun `emits today, then the new day after a clock change, and skips changes within the day`() = runBlocking {
        val clock = MovableClock(at("2026-12-14T23:50"))
        val changes = MutableSharedFlow<Unit>()
        val ticker = TodayTicker(clock) { changes }

        val days = mutableListOf<LocalDate>()
        val job = launch { ticker.observe().collect { days += it } }
        yieldUntil { days.size == 1 && changes.subscriptionCount.value > 0 }

        clock.now = at("2026-12-14T23:55") // same day: nothing new
        changes.emit(Unit)
        repeat(10) { yield() }
        assertEquals(listOf(LocalDate.of(2026, 12, 14)), days)

        clock.now = at("2026-12-15T07:00") // the user set the clock forward
        changes.emit(Unit)
        yieldUntil { days.size == 2 }
        job.cancel()

        assertEquals(listOf(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15)), days)
    }

    @Test
    fun `a time zone change can move today back a day`() = runBlocking {
        val clock = MovableClock(at("2026-12-15T05:00"))
        val changes = MutableSharedFlow<Unit>()
        val ticker = TodayTicker(clock) { changes }

        val days = mutableListOf<LocalDate>()
        val job = launch { ticker.observe().collect { days += it } }
        yieldUntil { days.size == 1 && changes.subscriptionCount.value > 0 }

        // Flying to London: 05:00 in Hanoi is 22:00 the day before there.
        clock.now = clock.now.withZoneSameInstant(ZoneId.of("Europe/London"))
        changes.emit(Unit)
        yieldUntil { days.size == 2 }
        job.cancel()

        assertEquals(listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 14)), days)
    }

    private suspend fun yieldUntil(condition: () -> Boolean) {
        withTimeout(5_000) { while (!condition()) yield() }
    }
}
