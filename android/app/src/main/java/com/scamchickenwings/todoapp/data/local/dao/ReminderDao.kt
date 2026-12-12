package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

/** Every reminder change must also set or cancel its alarm through ReminderScheduler (section 6). */
@Dao
interface ReminderDao {
    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Int): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE habit_id = :habitId")
    suspend fun getForHabit(habitId: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE habit_id = :habitId")
    fun observeForHabit(habitId: Long): Flow<ReminderEntity?>

    @Query("SELECT * FROM reminders WHERE todo_id = :todoId")
    suspend fun getForTodo(todoId: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE todo_id = :todoId")
    fun observeForTodo(todoId: Long): Flow<ReminderEntity?>

    // Reschedule after a reboot, app update, time zone change or turning the master switch back on (D08, D14)
    @Query("SELECT * FROM reminders WHERE is_enabled = 1")
    suspend fun getEnabled(): List<ReminderEntity>

    @Query("UPDATE reminders SET next_trigger_at = :triggerAt WHERE id = :id")
    suspend fun setNextTrigger(id: Int, triggerAt: Long?)

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>
}
