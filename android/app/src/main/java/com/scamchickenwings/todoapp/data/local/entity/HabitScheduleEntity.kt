package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Table habit_schedules (section 2a). The schedule for day D is the row with the largest effective_from that is ≤ D.
 * Do not edit or delete old rows, except when moving start_date (see the rules in the design doc).
 */
@Entity(
    tableName = "habit_schedules",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habit_id", "effective_from"], unique = true)],
)
data class HabitScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long,
    @ColumnInfo(name = "effective_from") val effectiveFrom: LocalDate,
    @ColumnInfo(name = "days_mask") val daysMask: Int,
    @ColumnInfo(name = "target_count", defaultValue = "1") val targetCount: Int = 1,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
