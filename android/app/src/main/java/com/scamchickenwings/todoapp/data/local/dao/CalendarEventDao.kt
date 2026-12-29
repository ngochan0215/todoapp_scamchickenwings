package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity

@Dao
interface CalendarEventDao {
    @Insert
    suspend fun insert(event: CalendarEventEntity): Long

    @Update
    suspend fun update(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM calendar_events WHERE todo_id IS NOT NULL")
    suspend fun getForTodos(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE habit_id IS NOT NULL ORDER BY id")
    suspend fun getForHabits(): List<CalendarEventEntity>

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAll()
}
