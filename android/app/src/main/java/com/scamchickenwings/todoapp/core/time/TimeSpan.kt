package com.scamchickenwings.todoapp.core.time

import java.time.Duration
import java.time.LocalTime

/** What the forms do with a start time and its optional end time on the same day (B07, G08). */
object TimeSpan {
    /** Moving the start moves the end with it, so the length stays, unless that would pass midnight. */
    fun endAfterMove(oldStart: LocalTime?, oldEnd: LocalTime?, newStart: LocalTime?): LocalTime? {
        if (newStart == null) return null
        if (oldStart == null || oldEnd == null) return oldEnd
        val moved = newStart.plus(Duration.between(oldStart, oldEnd))
        return if (moved > newStart) moved else oldEnd
    }

    /** Where the end picker opens: the chosen end, or an hour after the start. Nothing is set until OK. */
    fun suggestedEnd(start: LocalTime?, end: LocalTime?): LocalTime {
        if (start == null) return LocalTime.NOON
        return end ?: start.plusHours(1).takeIf { it > start } ?: LocalTime.of(23, 59)
    }
}
