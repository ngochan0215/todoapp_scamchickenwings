package com.scamchickenwings.todoapp.reminder

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * When a reminder fires next (section 6). Pure Kotlin: the current time and zone are parameters.
 * Reminder times are local, so every result must be worked out again when the zone changes (D14).
 */
object NextTrigger {
    const val SNOOZE_MS = 10 * MINUTE_MS

    /**
     * D12: the first habit day whose [time] is after [now], from [startDate] on. With [skipToday]
     * (today is already done or skipped, D16) the search starts tomorrow. Days in [breaks] are passed
     * over (G03).
     */
    fun forHabit(
        time: LocalTime,
        daysMask: Int,
        startDate: LocalDate,
        now: ZonedDateTime,
        skipToday: Boolean,
        breaks: List<HabitBreak> = emptyList(),
    ): Instant? {
        val today = now.toLocalDate()
        val first = maxOf(startDate, if (skipToday) today.plusDays(1) else today)
        // Eight days: today's time may have passed on a habit that is on once a week.
        return generateSequence(first) { it.plusDays(1) }
            .filterNot { day -> breaks.any { day in it } }
            .take(8)
            .filter { DaysMask.contains(daysMask, it.dayOfWeek) }
            .map { instantOf(it.atTime(time), now.zone) }
            .firstOrNull { it > now.toInstant() }
    }

    /** The instant of a local time; one inside a daylight-saving gap moves to just after it. */
    fun instantOf(at: LocalDateTime, zone: ZoneId): Instant = at.atZone(zone).toInstant()

    /**
     * D13: ten minutes from [nowMs]. A snooze is saved in next_trigger_at like any other trigger, and
     * is told apart by not being on a whole minute, which reminder times always are.
     */
    fun snoozeFrom(nowMs: Long): Long = (nowMs + SNOOZE_MS).let { if (it % MINUTE_MS == 0L) it + 1 else it }

    fun isSnooze(triggerAt: Long): Boolean = triggerAt % MINUTE_MS != 0L
}

private const val MINUTE_MS = 60_000L
