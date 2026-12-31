package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.HabitBreakEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** G03. There is at most one break that is not over yet; HabitBreakRepository sees to that. */
@Dao
interface HabitBreakDao {
    @Insert
    suspend fun insert(rest: HabitBreakEntity): Long

    @Update
    suspend fun update(rest: HabitBreakEntity)

    @Query("DELETE FROM habit_breaks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM habit_breaks ORDER BY start_date")
    fun observeAll(): Flow<List<HabitBreakEntity>>

    @Query("SELECT * FROM habit_breaks ORDER BY start_date")
    suspend fun getAll(): List<HabitBreakEntity>

    /** The break that [today] is in, or the next one. */
    @Query("SELECT * FROM habit_breaks WHERE end_date >= :today ORDER BY start_date LIMIT 1")
    suspend fun getOpen(today: LocalDate): HabitBreakEntity?
}
