package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.scamchickenwings.todoapp.core.util.DaysMask
import java.time.LocalDate
import java.time.LocalTime

/** Table habits (section 1). days_mask and target_count are copies of the latest habit_schedules row. */
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    @ColumnInfo(defaultValue = "star") val icon: String = "star",
    val color: String,
    @ColumnInfo(name = "days_mask", defaultValue = "127") val daysMask: Int = DaysMask.EVERY_DAY,
    @ColumnInfo(name = "start_date") val startDate: LocalDate,
    @ColumnInfo(name = "is_archived", defaultValue = "0") val isArchived: Boolean = false,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "target_count", defaultValue = "1") val targetCount: Int = 1,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** G08: when it is done, for its calendar event; not the reminder's time. */
    @ColumnInfo(name = "start_time") val startTime: LocalTime? = null,
    @ColumnInfo(name = "end_time") val endTime: LocalTime? = null,
)
