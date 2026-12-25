package com.scamchickenwings.todoapp.data.repository

import com.scamchickenwings.todoapp.core.util.TextNormalizer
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
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The only writer of todos. Keeps title_search in step with the title and done_at with is_done.
 * Writes throw [TodoRuleException] when a rule is broken.
 */
@Singleton
class TodoRepository
@Inject
constructor(
    db: AppDatabase,
    private val clock: Clock,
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
    suspend fun create(draft: TodoDraft): Long {
        requireValid(draft.validate(LocalDateTime.now(clock)))
        val now = clock.millis()
        val title = draft.title.trim()
        return todoDao.insert(
            TodoEntity(
                title = title,
                titleSearch = TextNormalizer.normalize(title),
                description = draft.description.trimToNull(),
                priority = draft.priority.toColumn(),
                dueDate = draft.dueDate,
                dueTime = draft.dueTime,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    /**
     * B04. Done state and repeat days stay as they are. Step 6 must recalculate the reminder here
     * when the deadline changes.
     */
    suspend fun update(id: Long, draft: TodoDraft) {
        val todo = getOrThrow(id)
        requireValid(draft.validate(LocalDateTime.now(clock), savedDate = todo.dueDate, savedTime = todo.dueTime))
        val title = draft.title.trim()
        todoDao.update(
            todo.copy(
                title = title,
                titleSearch = TextNormalizer.normalize(title),
                description = draft.description.trimToNull(),
                priority = draft.priority.toColumn(),
                dueDate = draft.dueDate,
                dueTime = draft.dueTime,
                // A repeating todo needs a due date (B13); the form has no repeat field yet
                repeatDaysMask = todo.repeatDaysMask.takeIf { draft.dueDate != null },
                updatedAt = clock.millis(),
            ),
        )
    }

    /** B05. The reminder row goes with it (CASCADE). Step 6 must cancel the alarm here first. */
    suspend fun delete(id: Long) = todoDao.deleteById(id)

    /**
     * B06. Marking it done again keeps the first done_at, so weekly counts do not move. Step 6 must
     * cancel the alarm when done and set it again when not done; B13 adds the next repeat here.
     */
    suspend fun setDone(id: Long, done: Boolean) {
        val todo = getOrThrow(id)
        if (todo.isDone == done) return
        val now = clock.millis()
        todoDao.update(todo.copy(isDone = done, doneAt = if (done) now else null, updatedAt = now))
    }

    private fun startOf(date: LocalDate): Long = date.atStartOfDay(clock.zone).toInstant().toEpochMilli()

    private suspend fun getOrThrow(id: Long): TodoEntity =
        todoDao.getById(id) ?: throw TodoRuleException(TodoError.NOT_FOUND)

    private fun requireValid(errors: Set<TodoError>) {
        if (errors.isNotEmpty()) throw TodoRuleException(errors)
    }

    private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }
}
