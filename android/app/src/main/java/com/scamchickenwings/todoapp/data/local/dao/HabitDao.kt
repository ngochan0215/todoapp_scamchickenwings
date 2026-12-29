package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitWithLog
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface HabitDao {
    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    // Call through the Repository: the alarm must be cancelled before deleting (CASCADE does not cancel alarms)
    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getById(id: Long): HabitEntity?

    @Query("SELECT * FROM habits WHERE id = :id")
    fun observeById(id: Long): Flow<HabitEntity?>

    @Query("SELECT * FROM habits WHERE is_archived = :archived ORDER BY sort_order, id")
    fun observeAll(archived: Boolean = false): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE is_archived = 1 ORDER BY updated_at DESC, id")
    fun observeArchived(): Flow<List<HabitEntity>>

    /** The archived ones too. */
    @Query("SELECT * FROM habits")
    fun observeEvery(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAll(): List<HabitEntity>

    /**
     * C02: habits due on [date], with that day's log.
     * [dayBit] = DaysMask.bitOf(date.dayOfWeek).
     */
    @Query(
        """
        SELECT h.*,
            l.id AS log_id, l.habit_id AS log_habit_id, l.log_date AS log_log_date,
            l.status AS log_status, l.count AS log_count, l.note AS log_note, l.logged_at AS log_logged_at
        FROM habits h
        LEFT JOIN habit_logs l ON l.habit_id = h.id AND l.log_date = :date
        WHERE h.is_archived = 0 AND h.start_date <= :date AND (h.days_mask & :dayBit) != 0
        ORDER BY h.sort_order, h.id
        """,
    )
    fun observeDueOn(date: LocalDate, dayBit: Int): Flow<List<HabitWithLog>>

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM habits")
    suspend fun nextSortOrder(): Int

    @Query("UPDATE habits SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("UPDATE habits SET is_archived = :archived, updated_at = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)
}
