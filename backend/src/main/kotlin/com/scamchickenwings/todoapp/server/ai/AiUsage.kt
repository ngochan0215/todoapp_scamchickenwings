package com.scamchickenwings.todoapp.server.ai

import java.time.Clock
import java.time.LocalDate
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

/** Counts plans per day, for each caller and for the whole server. */
interface AiUsage {
    /** Takes one of today's plans before the AI is asked. Throws [PlanException] when none is left, and counts nothing then. */
    fun take(caller: String): LocalDate

    /** The caller got no plan, so it does not count for them. It still counts for the server, which may have paid. */
    fun giveBack(caller: String, day: LocalDate)
}

@Repository
@Profile("!nodb")
class DatabaseAiUsage(private val jdbc: JdbcClient, private val properties: AiProperties, private val clock: Clock) : AiUsage {

    @Transactional
    override fun take(caller: String): LocalDate {
        val today = LocalDate.now(clock.withZone(properties.zone))
        // The caller first: one that is over its own limit does not hold up the row everyone shares
        if (!add(caller, today, properties.dailyLimitPerCaller) || !add(SERVER, today, properties.dailyLimitTotal)) {
            throw PlanException(PlanError.DAILY_LIMIT)
        }
        return today
    }

    @Transactional
    override fun giveBack(caller: String, day: LocalDate) {
        jdbc.sql("DELETE FROM ai_usage WHERE caller = ? AND day = ? AND count = 1").params(caller, day).update()
            .let { if (it == 0) jdbc.sql("UPDATE ai_usage SET count = count - 1 WHERE caller = ? AND day = ? AND count > 1").params(caller, day).update() }
    }

    /** One statement, so two requests at once cannot both take the last plan. */
    private fun add(caller: String, day: LocalDate, limit: Int): Boolean = limit > 0 && jdbc.sql(
        """
        INSERT INTO ai_usage (caller, day, count) VALUES (:caller, :day, 1)
        ON CONFLICT (caller, day) DO UPDATE SET count = ai_usage.count + 1 WHERE ai_usage.count < :limit
        """,
    ).param("caller", caller).param("day", day).param("limit", limit).update() == 1

    private companion object {
        const val SERVER = "server"
    }
}

/** For trying the planner without PostgreSQL (profile nodb). A restart forgets the counts. */
@Repository
@Profile("nodb")
class MemoryAiUsage(private val properties: AiProperties, private val clock: Clock) : AiUsage {
    private var day = LocalDate.MIN
    private val counts = mutableMapOf<String, Int>()
    private var total = 0

    @Synchronized
    override fun take(caller: String): LocalDate {
        val today = LocalDate.now(clock.withZone(properties.zone))
        if (today != day) {
            day = today
            counts.clear()
            total = 0
        }
        val used = counts[caller] ?: 0
        if (used >= properties.dailyLimitPerCaller || total >= properties.dailyLimitTotal) throw PlanException(PlanError.DAILY_LIMIT)
        counts[caller] = used + 1
        total++
        return today
    }

    @Synchronized
    override fun giveBack(caller: String, day: LocalDate) {
        if (day == this.day) counts.computeIfPresent(caller) { _, count -> if (count > 1) count - 1 else null }
    }
}
