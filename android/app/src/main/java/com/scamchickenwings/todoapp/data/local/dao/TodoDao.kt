package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

// Sort by deadline (B11): SQLite puts NULLs first in ascending order, so move them to the end
private const val ORDER_BY_DEADLINE = "due_date IS NULL, due_date, due_time IS NULL, due_time, id"

// [done] = null: return both states
private const val FILTER_DONE = "(:done IS NULL OR is_done = :done)"

@Dao
interface TodoDao {
    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Update
    suspend fun update(todo: TodoEntity)

    // Call through the Repository: the alarm must be cancelled before deleting
    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM todos WHERE id = :id")
    suspend fun getById(id: Long): TodoEntity?

    @Query("SELECT * FROM todos WHERE id = :id")
    fun observeById(id: Long): Flow<TodoEntity?>

    @Query("SELECT * FROM todos WHERE " + FILTER_DONE + " ORDER BY " + ORDER_BY_DEADLINE)
    fun observeByDeadline(done: Boolean? = null): Flow<List<TodoEntity>>

    /** S04's default list: every open todo, and those done since [fromMillis] (start of today). */
    @Query("SELECT * FROM todos WHERE is_done = 0 OR done_at >= :fromMillis ORDER BY " + ORDER_BY_DEADLINE)
    fun observeOpenOrDoneSince(fromMillis: Long): Flow<List<TodoEntity>>

    /** The Done filter (B10): todos done since [fromMillis], newest first. */
    @Query("SELECT * FROM todos WHERE is_done = 1 AND done_at >= :fromMillis ORDER BY done_at DESC, id DESC")
    fun observeDoneSince(fromMillis: Long): Flow<List<TodoEntity>>

    /** When the first todo still marked done was done, or null when none is. */
    @Query("SELECT MIN(done_at) FROM todos WHERE is_done = 1")
    fun observeFirstDoneAt(): Flow<Long?>

    /** done_at of the todos done in [fromMillis, toMillis), for the calendar's marks. */
    @Query("SELECT done_at FROM todos WHERE is_done = 1 AND done_at >= :fromMillis AND done_at < :toMillis")
    fun observeDoneAtBetween(fromMillis: Long, toMillis: Long): Flow<List<Long>>

    /** "Jump to a day": todos done in [fromMillis, toMillis), and todos due on [day]. */
    @Query(
        "SELECT * FROM todos WHERE (is_done = 1 AND done_at >= :fromMillis AND done_at < :toMillis)" +
            " OR due_date = :day ORDER BY " + ORDER_BY_DEADLINE,
    )
    fun observeOnDay(day: LocalDate, fromMillis: Long, toMillis: Long): Flow<List<TodoEntity>>

    /**
     * B09: [query] is already normalized like title_search (lowercase, no diacritics). instr instead of
     * LIKE, so "%" and "_" in the query are plain characters.
     */
    @Query(
        "SELECT * FROM todos WHERE instr(title_search, :query) > 0 AND " + FILTER_DONE +
            " ORDER BY " + ORDER_BY_DEADLINE,
    )
    fun search(query: String, done: Boolean? = null): Flow<List<TodoEntity>>

    /** C03: not done and due today or overdue; older dates (overdue) come first. */
    @Query(
        "SELECT * FROM todos WHERE is_done = 0 AND due_date IS NOT NULL AND due_date <= :today" +
            " ORDER BY " + ORDER_BY_DEADLINE,
    )
    fun observeDueBy(today: LocalDate): Flow<List<TodoEntity>>

    /**
     * B10, B12: overdue = not done and past the deadline; the end time counts when there is one, and without
     * any time it is only overdue once the day ends.
     */
    @Query(
        """
        SELECT * FROM todos
        WHERE is_done = 0 AND (due_date < :today OR (due_date = :today AND COALESCE(end_time, due_time) < :now))
        ORDER BY due_date, due_time, id
        """,
    )
    fun observeOverdue(today: LocalDate, now: LocalTime): Flow<List<TodoEntity>>

    /** E04: number of todos completed in the half-open range [fromMillis, toMillis). */
    @Query("SELECT COUNT(*) FROM todos WHERE done_at >= :fromMillis AND done_at < :toMillis")
    fun observeDoneCount(fromMillis: Long, toMillis: Long): Flow<Int>

    /**
     * B13: the todo that finishing another one at [createdAt] added, as long as it was not touched since.
     * Both are written in one transaction with the same time, which is what ties them together.
     */
    @Query(
        """
        SELECT * FROM todos
        WHERE created_at = :createdAt AND updated_at = :createdAt AND is_done = 0
            AND repeat_days_mask = :repeatDaysMask AND title = :title AND id != :id
        LIMIT 1
        """,
    )
    suspend fun getUntouchedRepeat(id: Long, title: String, repeatDaysMask: Int, createdAt: Long): TodoEntity?

    /** B15 */
    @Query("SELECT * FROM todos WHERE category_id = :categoryId ORDER BY " + ORDER_BY_DEADLINE)
    fun observeInCategory(categoryId: Long): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos")
    suspend fun getAll(): List<TodoEntity>
}
