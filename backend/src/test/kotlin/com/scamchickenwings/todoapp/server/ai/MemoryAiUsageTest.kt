package com.scamchickenwings.todoapp.server.ai

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MemoryAiUsageTest {
    private var now = Instant.parse("2026-12-31T05:00:00Z")
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
        override fun instant(): Instant = now
    }
    private val usage = MemoryAiUsage(
        AiProperties("mock", "", "", "", Duration.ofSeconds(1), dailyLimitPerCaller = 2, dailyLimitTotal = 3, zone = ZoneId.of("Asia/Ho_Chi_Minh")),
        clock,
    )

    private fun refused(caller: String) = assertEquals(PlanError.DAILY_LIMIT, assertFailsWith<PlanException> { usage.take(caller) }.error)

    @Test fun `each phone and all together have a limit, until the next day`() {
        repeat(2) { usage.take("a") }
        refused("a")
        usage.take("b")
        refused("b")
        now += Duration.ofHours(12) // past midnight in Viet Nam
        usage.take("a")
    }

    @Test fun `a plan given back counts only for the server`() {
        repeat(3) { usage.giveBack("a", usage.take("a")) }
        refused("a")
    }
}
