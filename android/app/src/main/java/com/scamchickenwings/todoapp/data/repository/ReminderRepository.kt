package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.reminder.ReminderScheduler
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The only writer of reminders. HabitRepository and TodoRepository save the row inside their own
 * transaction, then call refresh once it is committed, so an alarm never runs ahead of the data.
 */
@Singleton
class ReminderRepository
@Inject
constructor(
    db: AppDatabase,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    private val dao = db.reminderDao()

    /** D01: null when the habit has never had a reminder, or it was removed. */
    fun observeForHabit(habitId: Long): Flow<HabitReminder?> =
        dao.observeForHabit(habitId).map { row -> row?.let { HabitReminder(it.remindTime, it.isEnabled) } }

    /** D02 */
    fun observeForTodo(todoId: Long): Flow<TodoReminder?> = dao.observeForTodo(todoId).map { it?.toTodoReminder() }

    internal suspend fun getForTodo(todoId: Long): TodoReminder? = dao.getForTodo(todoId)?.toTodoReminder()

    /** Returns the id of a removed reminder, for [cancel] once the transaction is over. */
    internal suspend fun saveForHabit(habitId: Long, reminder: HabitReminder?): Int? = save(
        saved = dao.getForHabit(habitId),
        wanted = reminder?.let { row(it.time, it.enabled).copy(habitId = habitId) },
    )

    /** Like [saveForHabit]. */
    internal suspend fun saveForTodo(todoId: Long, reminder: TodoReminder?): Int? = save(
        saved = dao.getForTodo(todoId),
        wanted = reminder?.let {
            row(it.at.toLocalTime(), it.enabled).copy(todoId = todoId, remindDate = it.at.toLocalDate())
        },
    )

    /** G01: moves the reminder with its todo, by the same number of days. */
    internal suspend fun shiftForTodo(todoId: Long, days: Long) {
        val saved = dao.getForTodo(todoId) ?: return
        val date: LocalDate = saved.remindDate ?: return
        dao.update(saved.copy(remindDate = date.plusDays(days), nextTriggerAt = null))
    }

    internal suspend fun refreshHabit(habitId: Long) = scheduler.refreshHabit(habitId)

    internal suspend fun refreshTodo(todoId: Long) = scheduler.refreshTodo(todoId)

    /** D07: before the habit is deleted, because its reminder row goes with it. */
    internal suspend fun cancelForHabit(habitId: Long) {
        dao.getForHabit(habitId)?.let { scheduler.cancel(it.id) }
    }

    internal suspend fun cancelForTodo(todoId: Long) {
        dao.getForTodo(todoId)?.let { scheduler.cancel(it.id) }
    }

    /** Never inside a transaction: the scheduler has its own lock and writes to the database under it. */
    internal suspend fun cancel(reminderId: Int) = scheduler.cancel(reminderId)

    /** For [cancel], when every habit and todo is about to go or be replaced (P10, F13). */
    internal suspend fun allIds(): List<Int> = dao.getAll().map { it.id }

    internal suspend fun refreshAll() = scheduler.refreshAll()

    private fun row(time: LocalTime, enabled: Boolean) =
        ReminderEntity(remindTime = time.withSecond(0).withNano(0), isEnabled = enabled, createdAt = clock.millis())

    /** Keeps the row's id, which is the alarm's request code, and leaves an unchanged reminder's snooze alone. */
    private suspend fun save(saved: ReminderEntity?, wanted: ReminderEntity?): Int? {
        if (saved == null) {
            if (wanted != null) dao.insert(wanted)
            return null
        }
        if (wanted == null) {
            dao.deleteById(saved.id)
            return saved.id
        }
        val same = saved.remindDate == wanted.remindDate &&
            saved.remindTime == wanted.remindTime &&
            saved.isEnabled == wanted.isEnabled
        if (!same) dao.update(wanted.copy(id = saved.id, createdAt = saved.createdAt))
        return null
    }
}

private fun ReminderEntity.toTodoReminder(): TodoReminder? =
    remindDate?.let { TodoReminder(it.atTime(remindTime), isEnabled) }
