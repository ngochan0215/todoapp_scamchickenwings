package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.core.util.TextNormalizer
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The only writer of todos. Keeps title_search in step with the title and done_at with is_done.
 * Writes throw [TodoRuleException] when a rule is broken. Every write ends with a calendar sync
 * request (G07), which does nothing unless the user connected Google Calendar.
 */
@Singleton
class TodoRepository
@Inject
constructor(
    private val db: AppDatabase,
    private val clock: Clock,
    private val reminders: ReminderRepository,
    private val calendarSync: CalendarSyncScheduler,
) {
    private val todoDao = db.todoDao()

    /** B02: every todo by deadline, those without one last. [done] = null returns both states. */
    fun observeTodos(done: Boolean? = null): Flow<List<Todo>> =
        todoDao.observeByDeadline(done).map { list -> list.map { it.toModel() } }

    /** S04's default list: open todos and those done today, by deadline. Older done todos stay in the database. */
    fun observeOpenAndDoneOn(today: LocalDate): Flow<List<Todo>> =
        todoDao.observeOpenOrDoneSince(startOf(today)).map { list -> list.map { it.toModel() } }

    /** The Done filter (B10): todos done from the start of [from], newest first. */
    fun observeDoneSince(from: LocalDate): Flow<List<Todo>> =
        todoDao.observeDoneSince(startOf(from)).map { list -> list.map { it.toModel() } }

    /** The local day the first todo still marked done was done, or null when none is. */
    fun observeFirstDoneDay(): Flow<LocalDate?> =
        todoDao.observeFirstDoneAt().map { millis -> millis?.let { Instant.ofEpochMilli(it).atZone(clock.zone).toLocalDate() } }

    /** The days of [month] on which at least one todo was done, for the calendar. */
    fun observeDoneDays(month: YearMonth): Flow<Set<LocalDate>> =
        todoDao.observeDoneAtBetween(startOf(month.atDay(1)), startOf(month.plusMonths(1).atDay(1)))
            .map { list -> list.mapTo(HashSet()) { Instant.ofEpochMilli(it).atZone(clock.zone).toLocalDate() } }

    /** "Jump to a day": todos done on [day] (local time) and todos due on [day]. */
    fun observeOnDay(day: LocalDate): Flow<List<Todo>> =
        todoDao.observeOnDay(day, startOf(day), startOf(day.plusDays(1))).map { list -> list.map { it.toModel() } }

    /** B03: emits null once the todo is deleted. */
    fun observeTodo(id: Long): Flow<Todo?> = todoDao.observeById(id).map { it?.toModel() }

    /** C03: not done and due on [today] or earlier, overdue first. Todos without a deadline are left out. */
    fun observeDueBy(today: LocalDate): Flow<List<Todo>> =
        todoDao.observeDueBy(today).map { list -> list.map { it.toModel() } }

    /** B15: every todo in a category, done or not, by deadline. */
    fun observeInCategory(categoryId: Long): Flow<List<Todo>> =
        todoDao.observeInCategory(categoryId).map { list -> list.map { it.toModel() } }

    /** B09: [query] is normalized like title_search, so diacritics and case do not matter. */
    fun search(query: String, done: Boolean? = null): Flow<List<Todo>> =
        todoDao.search(TextNormalizer.normalize(query), done).map { list -> list.map { it.toModel() } }

    /**
     * C05, E04: todos completed from the start of [from] to the start of [toExclusive], in local
     * time. A todo done at 23:59:30 on the last day still counts.
     */
    fun observeDoneCount(from: LocalDate, toExclusive: LocalDate): Flow<Int> =
        todoDao.observeDoneCount(startOf(from), startOf(toExclusive))

    /** B01, B07. Returns the new todo's id. */
    suspend fun create(draft: TodoDraft): Long = insert(draft).also { announce(it) }

    /**
     * [create] without [announce], for a caller that adds several things in one transaction (H03) and
     * announces them after it, because the scheduler has its own lock.
     */
    internal suspend fun insert(draft: TodoDraft): Long {
        requireValid(draft.validate(LocalDateTime.now(clock)))
        val now = clock.millis()
        val title = draft.title.trim()
        return db.withTransaction {
            todoDao.insert(
                TodoEntity(
                    title = title,
                    titleSearch = TextNormalizer.normalize(title),
                    description = draft.description.trimToNull(),
                    priority = draft.priority.toColumn(),
                    dueDate = draft.dueDate,
                    dueTime = draft.dueTime,
                    endTime = draft.endTime,
                    repeatDaysMask = draft.repeatDaysMask,
                    categoryId = existingCategory(draft.categoryId),
                    createdAt = now,
                    updatedAt = now,
                ),
            ).also { reminders.saveForTodo(it, draft.reminder) }
        }
    }

    /** Sets the alarm of a todo made by [insert] and sends it to the calendar. */
    internal suspend fun announce(id: Long) {
        reminders.refreshTodo(id)
        calendarSync.requestSync()
    }

    /** B04. Done state stays as it is. */
    suspend fun update(id: Long, draft: TodoDraft) {
        val title = draft.title.trim()
        val removedReminder = db.withTransaction {
            val todo = getOrThrow(id)
            requireValid(
                draft.validate(
                    LocalDateTime.now(clock),
                    savedDate = todo.dueDate,
                    savedTime = todo.dueTime,
                    savedEnd = todo.endTime,
                    savedReminder = reminders.getForTodo(id),
                ),
            )
            todoDao.update(
                todo.copy(
                    title = title,
                    titleSearch = TextNormalizer.normalize(title),
                    description = draft.description.trimToNull(),
                    priority = draft.priority.toColumn(),
                    dueDate = draft.dueDate,
                    dueTime = draft.dueTime,
                    endTime = draft.endTime,
                    repeatDaysMask = draft.repeatDaysMask,
                    categoryId = existingCategory(draft.categoryId),
                    updatedAt = clock.millis(),
                ),
            )
            reminders.saveForTodo(id, draft.reminder)
        }
        removedReminder?.let { reminders.cancel(it) }
        reminders.refreshTodo(id)
        calendarSync.requestSync()
    }

    /** B05. The reminder row goes with it (CASCADE), so the alarm is cancelled first (D07). */
    suspend fun delete(id: Long) {
        reminders.cancelForTodo(id)
        todoDao.deleteById(id)
        calendarSync.requestSync()
    }

    /**
     * B06. Marking it done again keeps the first done_at, so weekly counts do not move. The
     * alarm is cancelled when done, and set again when not done if its time is still ahead (D07).
     *
     * B13: finishing a repeating todo adds the next one, and returns its due date. Marking it not done
     * takes that one away again, unless it was changed or finished in the meantime.
     */
    suspend fun setDone(id: Long, done: Boolean): LocalDate? {
        // Before the transaction, because the scheduler has its own lock (see ReminderRepository.cancel)
        val repeat = if (done) null else todoDao.getById(id)?.let { untouchedRepeatOf(it) }
        if (repeat != null) reminders.cancelForTodo(repeat.id)
        var next: Pair<Long, LocalDate>? = null
        db.withTransaction {
            val todo = getOrThrow(id)
            if (todo.isDone == done) return@withTransaction
            val now = clock.millis()
            todoDao.update(todo.copy(isDone = done, doneAt = if (done) now else null, updatedAt = now))
            if (done) next = addNextRepeat(todo, now) else repeat?.let { todoDao.deleteById(it.id) }
        }
        reminders.refreshTodo(id)
        next?.let { (nextId, _) -> reminders.refreshTodo(nextId) }
        calendarSync.requestSync()
        return next?.second
    }

    /** The category may have been deleted while the form was open; the todo is then saved without one. */
    private suspend fun existingCategory(id: Long?): Long? = id?.takeIf { db.categoryDao().getById(it) != null }

    /** The same todo on its next repeat day. Its reminder keeps its time and its distance to the deadline. */
    private suspend fun addNextRepeat(todo: TodoEntity, now: Long): Pair<Long, LocalDate>? {
        val due = todo.dueDate ?: return null
        val nextDue = todo.toModel().nextRepeatDate(LocalDateTime.now(clock)) ?: return null
        val nextId = todoDao.insert(
            todo.copy(id = 0, dueDate = nextDue, isDone = false, doneAt = null, createdAt = now, updatedAt = now),
        )
        reminders.getForTodo(todo.id)?.let {
            reminders.saveForTodo(nextId, it.copy(at = it.at.plusDays(ChronoUnit.DAYS.between(due, nextDue))))
        }
        return nextId to nextDue
    }

    private suspend fun untouchedRepeatOf(todo: TodoEntity): TodoEntity? {
        val doneAt = todo.doneAt ?: return null
        val mask = todo.repeatDaysMask ?: return null
        return todoDao.getUntouchedRepeat(todo.id, todo.title, mask, doneAt)
    }

    /**
     * G01 "Tear off and move": the open todos in [ids] that are due on [today] or earlier go to the
     * next day, keeping their time, in one transaction. Todos done or moved in the meantime are left
     * alone. A reminder moves by as many days as its todo. Returns each moved todo's previous due
     * date, for Undo.
     */
    suspend fun moveToNextDay(ids: Collection<Long>, today: LocalDate): Map<Long, LocalDate> {
        val tomorrow = today.plusDays(1)
        val now = clock.millis()
        val moved = db.withTransaction {
            buildMap {
                for (id in ids) {
                    val todo = todoDao.getById(id) ?: continue
                    val due = todo.dueDate ?: continue
                    if (todo.isDone || due > today) continue
                    todoDao.update(todo.copy(dueDate = tomorrow, updatedAt = now))
                    reminders.shiftForTodo(id, ChronoUnit.DAYS.between(due, tomorrow))
                    put(id, due)
                }
            }
        }
        moved.keys.forEach { reminders.refreshTodo(it) }
        calendarSync.requestSync()
        return moved
    }

    /**
     * Undo of [moveToNextDay]: puts back the due dates it returned. Skips the past-date rule on
     * purpose, because these are the dates the todos had. A todo deleted or given another date since
     * is left alone.
     */
    suspend fun restoreDueDates(previous: Map<Long, LocalDate>, movedTo: LocalDate) {
        db.withTransaction {
            val now = clock.millis()
            for ((id, due) in previous) {
                val todo = todoDao.getById(id) ?: continue
                if (todo.dueDate != movedTo) continue
                todoDao.update(todo.copy(dueDate = due, updatedAt = now))
                reminders.shiftForTodo(id, ChronoUnit.DAYS.between(movedTo, due))
            }
        }
        previous.keys.forEach { reminders.refreshTodo(it) }
        calendarSync.requestSync()
    }

    private fun startOf(date: LocalDate): Long = date.atStartOfDay(clock.zone).toInstant().toEpochMilli()

    private suspend fun getOrThrow(id: Long): TodoEntity =
        todoDao.getById(id) ?: throw TodoRuleException(TodoError.NOT_FOUND)

    private fun requireValid(errors: Set<TodoError>) {
        if (errors.isNotEmpty()) throw TodoRuleException(errors)
    }

    private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }
}
