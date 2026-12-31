package com.scamchickenwings.todoapp.domain.model

import kotlinx.serialization.Serializable

/** G04: what a focus session is for; [name] as it was when the timer started. */
@Serializable
data class FocusTarget(val kind: Kind, val id: Long, val name: String) {
    enum class Kind { HABIT, TODO }
}

enum class FocusPhase {
    FOCUS,

    /** The time is up; the user picks a break, another session, or neither. */
    FOCUS_OVER,
    BREAK,
    BREAK_OVER,
}

/** G04: the one timer there can be. Pure data, so every change is a copy that is saved. */
@Serializable
data class FocusSession(
    val target: FocusTarget,
    /** The length the user chose; it decides the break's too. */
    val minutes: Int,
    val phase: FocusPhase,
    /** Epoch ms; null while paused or over. */
    val endsAt: Long? = null,
    /** Left when it was paused. */
    val remainingMs: Long = 0,
    /** After a session on a habit counted several times a day (A16): today's count, as in "5 of 8". */
    val count: Int? = null,
    val targetCount: Int? = null,
) {
    val isRunning: Boolean get() = endsAt != null
    val isPaused: Boolean get() = endsAt == null && (phase == FocusPhase.FOCUS || phase == FocusPhase.BREAK)

    val breakMinutes: Int get() = breakFor(minutes)

    /** The length of this phase. */
    val phaseMs: Long get() = (if (phase == FocusPhase.BREAK) breakMinutes else minutes) * MINUTE_MS

    fun leftAt(nowMs: Long): Long = when {
        endsAt != null -> (endsAt - nowMs).coerceIn(0, phaseMs)
        isPaused -> remainingMs
        else -> 0
    }

    fun isDue(nowMs: Long): Boolean = endsAt != null && endsAt <= nowMs

    fun pausedAt(nowMs: Long): FocusSession =
        if (isRunning) copy(remainingMs = leftAt(nowMs), endsAt = null) else this

    fun resumedAt(nowMs: Long): FocusSession =
        if (isPaused) copy(endsAt = nowMs + remainingMs, remainingMs = 0) else this

    fun breakFrom(nowMs: Long): FocusSession =
        copy(phase = FocusPhase.BREAK, endsAt = nowMs + breakMinutes * MINUTE_MS, count = null, targetCount = null)

    companion object {
        private const val MINUTE_MS = 60_000L
        const val DEFAULT_MINUTES = 25

        /** What the timer offers, shortest first. */
        val LENGTHS = listOf(15, DEFAULT_MINUTES, 50)

        fun breakFor(minutes: Int): Int = if (minutes >= 50) 10 else 5

        fun start(target: FocusTarget, minutes: Int, nowMs: Long) =
            FocusSession(target, minutes, FocusPhase.FOCUS, endsAt = nowMs + minutes * MINUTE_MS)
    }
}
