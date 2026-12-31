package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.FocusTarget
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.reminder.FocusAlarm
import com.scamchickenwings.todoapp.reminder.FocusNotifier
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * G04: the focus timer. Only the moment it ends is saved, with an alarm for that moment, so nothing has
 * to run meanwhile. [refresh] can run at any time and any number of times: a session that is over is
 * finished, and counted, once.
 */
@Singleton
class FocusRepository
@Inject
constructor(
    private val store: SettingsDataStore,
    private val habits: HabitRepository,
    private val alarm: FocusAlarm,
    private val notifier: FocusNotifier,
    private val clock: Clock,
) {
    // The screen, the alarm and an app start may all find the same session over.
    private val mutex = Mutex()

    /** Null when no timer is on. */
    val session: Flow<FocusSession?> = store.focusSession

    suspend fun start(target: FocusTarget, minutes: Int) = change { FocusSession.start(target, minutes, clock.millis()) }

    suspend fun pause() = change { it?.pausedAt(clock.millis()) }

    suspend fun resume() = change { it?.resumedAt(clock.millis()) }

    suspend fun startBreak() = change { it?.breakFrom(clock.millis()) }

    /** Another session of the same length for the same habit or todo. */
    suspend fun startAgain() = change { it?.let { last -> FocusSession.start(last.target, last.minutes, clock.millis()) } }

    /** Stops it without counting anything. */
    suspend fun clear() = change { null }

    /** When the alarm goes off, when the screen reaches 0:00, and when the app or phone starts. */
    suspend fun refresh() = locked {
        val saved = store.focusSession.first() ?: return@locked
        val endsAt = saved.endsAt ?: return@locked
        if (!saved.isDue(clock.millis())) {
            alarm.set(endsAt)
            return@locked
        }
        val over = when (saved.phase) {
            FocusPhase.FOCUS -> count(saved, endsAt).copy(phase = FocusPhase.FOCUS_OVER, endsAt = null)
            else -> saved.copy(phase = FocusPhase.BREAK_OVER, endsAt = null)
        }
        store.setFocusSession(over)
        alarm.cancel()
        notifier.show(over)
    }

    /**
     * One more on a habit counted several times a day (A16), for the day the session ended on. The other
     * habits and todos are left to the user, because one session rarely finishes them.
     */
    private suspend fun count(session: FocusSession, endedAt: Long): FocusSession {
        if (session.target.kind != FocusTarget.Kind.HABIT) return session
        val habit = habits.observeHabit(session.target.id).first() ?: return session
        if (habit.targetCount == 1) return session
        val day = Instant.ofEpochMilli(endedAt).atZone(clock.zone).toLocalDate()
        try {
            habits.checkIn(habit.id, day)
        } catch (_: HabitRuleException) {
            // Noticed only the next day, or no longer one of its days: nothing to count it for.
            return session
        }
        val log = habits.observeLogsOn(day).first().first { it.habitId == habit.id && it.status == HabitLogStatus.DONE }
        return session.copy(count = log.count, targetCount = habit.targetCount)
    }

    private suspend fun change(next: (FocusSession?) -> FocusSession?) = locked {
        val changed = next(store.focusSession.first())
        store.setFocusSession(changed)
        notifier.cancel()
        val endsAt = changed?.endsAt
        if (endsAt == null) alarm.cancel() else alarm.set(endsAt)
    }

    // Not cancellable: leaving the screen right after a tap must not leave the alarm behind the data.
    private suspend fun locked(block: suspend () -> Unit) =
        withContext(NonCancellable) { mutex.withLock { block() } }
}
