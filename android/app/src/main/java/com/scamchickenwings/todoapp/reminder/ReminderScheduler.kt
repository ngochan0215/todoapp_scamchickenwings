package com.scamchickenwings.todoapp.reminder

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.data.repository.toModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Brings every alarm in line with the database and settings. */
fun interface ReminderSync {
    suspend fun refreshAll()
}

/**
 * The only place that sets or cancels alarms (section 6). Everything goes through [refresh], which
 * reads the reminder and its habit or todo, shows it if its time has come, and sets the next alarm.
 * It can run at any moment and any number of times: next_trigger_at says what is still owed, so a
 * reminder is shown once even when an alarm and an app start handle it together.
 */
@Singleton
class ReminderScheduler
@Inject
constructor(
    db: AppDatabase,
    private val settings: SettingsDataStore,
    private val alarms: Alarms,
    private val notifier: ReminderNotifier,
    private val clock: Clock,
) : ReminderSync {
    private val reminderDao = db.reminderDao()
    private val habitDao = db.habitDao()
    private val logDao = db.habitLogDao()
    private val breakDao = db.habitBreakDao()
    private val todoDao = db.todoDao()

    // The app, the receivers and the worker share one process but not one thread.
    private val mutex = Mutex()

    /** After a change to the habit, its reminder or today's check-in (D01, D07, D16). */
    suspend fun refreshHabit(habitId: Long) = locked { reminderDao.getForHabit(habitId)?.let { refresh(it) } }

    /** After a change to the todo, its reminder or its done state (D02, D07). */
    suspend fun refreshTodo(todoId: Long) = locked { reminderDao.getForTodo(todoId)?.let { refresh(it) } }

    /** D12: the alarm fired. A stale alarm finds nothing owed and only checks the next one. */
    suspend fun onAlarm(reminderId: Int) = locked { reminderDao.getById(reminderId)?.let { refresh(it) } }

    /**
     * After a reboot or update (D08), a clock or zone change (D14), a new permission (D15), the master
     * switch (D05), and as the background check (D09). Reminders missed meanwhile are shown now.
     */
    override suspend fun refreshAll() = locked { reminderDao.getAll().forEach { refresh(it) } }

    /** D13: again in ten minutes, on the same alarm. The habit's next regular day is worked out after that. */
    suspend fun snooze(reminderId: Int) = locked {
        notifier.cancel(reminderId)
        val reminder = reminderDao.getById(reminderId) ?: return@locked
        refresh(reminder.copy(nextTriggerAt = NextTrigger.snoozeFrom(clock.millis())))
    }

    /** D07: before the reminder's row goes, because deleting a row does not cancel its alarm. */
    suspend fun cancel(reminderId: Int) = locked {
        alarms.cancel(reminderId)
        notifier.cancel(reminderId)
    }

    // Not cancellable: leaving a screen right after a tap must not leave the alarm behind the data.
    private suspend fun locked(block: suspend () -> Unit) =
        withContext(NonCancellable) { mutex.withLock { block() } }

    private suspend fun refresh(reminder: ReminderEntity) {
        val now = ZonedDateTime.now(clock)
        val habit = reminder.habitId?.let { habitDao.getById(it) }?.takeIf { reminder.isEnabled && !it.isArchived }
        val todo = reminder.todoId?.let { todoDao.getById(it) }?.takeIf { reminder.isEnabled && !it.isDone }
        if ((habit != null || todo != null) && !settings.settings.first().notificationsEnabled) {
            silence(reminder, now.toInstant().toEpochMilli())
            return
        }
        val next = when {
            habit != null -> refreshHabit(reminder, habit, now)
            todo != null -> refreshTodo(reminder, todo, now)
            else -> {
                notifier.cancel(reminder.id)
                null
            }
        }
        reminderDao.setNextTrigger(reminder.id, next)
        if (next == null) alarms.cancel(reminder.id) else alarms.set(reminder.id, next)
    }

    /**
     * The master switch is off (D05): no alarm, and only a snooze still ahead is remembered. Regular
     * times can be worked out again when the switch comes back on, but a snooze is saved nowhere else.
     */
    private suspend fun silence(reminder: ReminderEntity, nowMs: Long) {
        notifier.cancel(reminder.id)
        alarms.cancel(reminder.id)
        val snoozed = reminder.nextTriggerAt?.takeIf { it > nowMs && NextTrigger.isSnooze(it) }
        reminderDao.setNextTrigger(reminder.id, snoozed)
    }

    private suspend fun refreshHabit(reminder: ReminderEntity, habit: HabitEntity, now: ZonedDateTime): Long? {
        val today = now.toLocalDate()
        val log = logDao.get(habit.id, today)
        // Fewer check-ins than the target (A16) is not done yet, so it still gets its reminder.
        // A day off (G03) is like a skipped one.
        val breaks = breakDao.getAll().map { it.toModel() }
        val handled = breaks.any { today in it } ||
            (log != null && (log.status == HabitLogEntity.STATUS_SKIPPED || log.count >= habit.targetCount))
        if (handled) notifier.cancel(reminder.id)
        val open = !handled && today >= habit.startDate && DaysMask.contains(habit.daysMask, today.dayOfWeek)
        val regular = NextTrigger
            .forHabit(reminder.remindTime, habit.daysMask, habit.startDate, now, skipToday = handled, breaks)
            ?.toEpochMilli()

        // Only today can be checked in, so a reminder owed from an earlier day is dropped.
        val owed = reminder.nextTriggerAt?.takeIf { open && dayOf(it, now) == today } ?: return regular
        val nowMs = now.toInstant().toEpochMilli()
        if (owed <= nowMs) {
            notifier.show(
                ReminderNotice(
                    reminderId = reminder.id,
                    title = habit.name,
                    target = NoticeTarget.Habit(habit.id, today, log?.count ?: 0, habit.targetCount),
                ),
            )
            return regular
        }
        if (!NextTrigger.isSnooze(owed)) return regular
        val snoozed = minOf(owed, NextTrigger.snoozeFrom(nowMs))
        return if (regular == null) snoozed else minOf(snoozed, regular)
    }

    private fun refreshTodo(reminder: ReminderEntity, todo: TodoEntity, now: ZonedDateTime): Long? {
        val date = reminder.remindDate ?: return null
        val nowMs = now.toInstant().toEpochMilli()
        val regular = NextTrigger.instantOf(date.atTime(reminder.remindTime), now.zone).toEpochMilli()
        val owed = reminder.nextTriggerAt
        val snoozed = owed != null && NextTrigger.isSnooze(owed)
        return when {
            // Not set before (or already shown): only a time still ahead counts.
            owed == null -> regular.takeIf { it > nowMs }
            // Its time came, or a zone change moved it into the past before it was shown.
            owed <= nowMs || (!snoozed && regular <= nowMs) -> {
                notifier.show(
                    ReminderNotice(reminder.id, todo.title, NoticeTarget.Todo(todo.id, todo.dueDate, todo.dueTime)),
                )
                null
            }
            snoozed -> minOf(owed, NextTrigger.snoozeFrom(nowMs))
            else -> regular
        }
    }

    /** The local day a trigger belongs to; a snooze belongs to the day it was asked for. */
    private fun dayOf(triggerAt: Long, now: ZonedDateTime): LocalDate {
        val asked = if (NextTrigger.isSnooze(triggerAt)) triggerAt - NextTrigger.SNOOZE_MS else triggerAt
        return Instant.ofEpochMilli(asked).atZone(now.zone).toLocalDate()
    }
}
