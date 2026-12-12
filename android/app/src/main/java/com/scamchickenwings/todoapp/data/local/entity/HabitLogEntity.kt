package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Table habit_logs (section 2). UNIQUE (habit_id, log_date): one row per day; this index also serves lookups by habit_id.
 * The log_date rules (between start_date and today, on a scheduled day) are checked in the Repository.
 */
@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "log_date"], unique = true),
        Index(value = ["log_date"]),
    ],
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long,
    @ColumnInfo(name = "log_date") val logDate: LocalDate,
    @ColumnInfo(defaultValue = "1") val status: Int = STATUS_DONE,
    // When status = 2 (skipped), count = 0
    @ColumnInfo(defaultValue = "1") val count: Int = 1,
    val note: String? = null,
    @ColumnInfo(name = "logged_at") val loggedAt: Long,
) {
    companion object {
        const val STATUS_DONE = 1
        const val STATUS_SKIPPED = 2
    }
}
