package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface HabitScheduleDao {
    @Insert
    suspend fun insert(schedule: HabitScheduleEntity): Long

    @Update
    suspend fun update(schedule: HabitScheduleEntity)

    @Query("SELECT * FROM habit_schedules WHERE habit_id = :habitId ORDER BY effective_from")
    suspend fun getForHabit(habitId: Long): List<HabitScheduleEntity>

    /** Statistics load all schedules in one query, then look them up by date with ScheduleResolver (section 2a). */
    @Query("SELECT * FROM habit_schedules ORDER BY habit_id, effective_from")
    fun observeAll(): Flow<List<HabitScheduleEntity>>

    /** Schedule in effect on [date]: the row with the largest effective_from that is ≤ date. */
    @Query(
        """
        SELECT * FROM habit_schedules
        WHERE habit_id = :habitId AND effective_from <= :date
        ORDER BY effective_from DESC LIMIT 1
        """,
    )
    suspend fun getEffectiveOn(habitId: Long, date: LocalDate): HabitScheduleEntity?

    // Schedule edited twice in one day: update that day's row instead of adding another
    @Query("SELECT * FROM habit_schedules WHERE habit_id = :habitId AND effective_from = :date")
    suspend fun getStartingOn(habitId: Long, date: LocalDate): HabitScheduleEntity?

    // Only used when moving start_date later
    @Query("DELETE FROM habit_schedules WHERE habit_id = :habitId AND effective_from < :date")
    suspend fun deleteBefore(habitId: Long, date: LocalDate)

    @Query("SELECT * FROM habit_schedules")
    suspend fun getAll(): List<HabitScheduleEntity>
}
