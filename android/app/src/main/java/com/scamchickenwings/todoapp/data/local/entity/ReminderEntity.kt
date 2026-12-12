package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime

/**
 * Table reminders (section 4). id is used as the PendingIntent requestCode.
 * Exactly one of habit_id and todo_id is non-NULL; each habit or todo has at most one reminder (UNIQUE).
 */
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TodoEntity::class,
            parentColumns = ["id"],
            childColumns = ["todo_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id"], unique = true),
        Index(value = ["todo_id"], unique = true),
    ],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long? = null,
    @ColumnInfo(name = "todo_id") val todoId: Long? = null,
    // Only used for todos (one-time reminder); NULL for habits
    @ColumnInfo(name = "remind_date") val remindDate: LocalDate? = null,
    @ColumnInfo(name = "remind_time") val remindTime: LocalTime,
    @ColumnInfo(name = "is_enabled", defaultValue = "1") val isEnabled: Boolean = true,
    @ColumnInfo(name = "next_trigger_at") val nextTriggerAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
