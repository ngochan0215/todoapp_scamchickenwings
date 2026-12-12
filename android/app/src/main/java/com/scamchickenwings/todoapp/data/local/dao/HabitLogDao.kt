package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Does not use @Upsert: on a duplicate (habit_id, log_date), Upsert updates by primary key, so a new row (id = 0) matches nothing.
 * The Repository reads that day's row first, then inserts or updates.
 */
@Dao
interface HabitLogDao {
    @Insert
    suspend fun insert(log: HabitLogEntity): Long

    @Update
    suspend fun update(log: HabitLogEntity)

    @Query("SELECT * FROM habit_logs WHERE habit_id = :habitId AND log_date = :date")
    suspend fun get(habitId: Long, date: LocalDate): HabitLogEntity?

    // Undoing a check-in (A08) = deleting the row
    @Query("DELETE FROM habit_logs WHERE habit_id = :habitId AND log_date = :date")
    suspend fun delete(habitId: Long, date: LocalDate)

    @Query("SELECT * FROM habit_logs WHERE habit_id = :habitId ORDER BY log_date")
    fun observeForHabit(habitId: Long): Flow<List<HabitLogEntity>>

    /** Weekly report and heatmap: all logs in [from, to] (both ends inclusive). */
    @Query("SELECT * FROM habit_logs WHERE log_date BETWEEN :from AND :to ORDER BY habit_id, log_date")
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<HabitLogEntity>>

    // Moving start_date later is only allowed when there are no logs before the new date
    @Query("SELECT EXISTS(SELECT 1 FROM habit_logs WHERE habit_id = :habitId AND log_date < :date)")
    suspend fun existsBefore(habitId: Long, date: LocalDate): Boolean

    @Query("SELECT * FROM habit_logs")
    suspend fun getAll(): List<HabitLogEntity>
}
