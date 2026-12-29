package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Table habit_breaks (G03): days off for all habits, both ends included. Rows of past breaks stay,
 * because the statistics of those days still need them.
 */
@Entity(tableName = "habit_breaks")
data class HabitBreakEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "start_date") val startDate: LocalDate,
    @ColumnInfo(name = "end_date") val endDate: LocalDate,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
