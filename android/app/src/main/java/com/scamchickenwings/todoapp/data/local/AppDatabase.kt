package com.scamchickenwings.todoapp.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.scamchickenwings.todoapp.data.local.dao.CalendarEventDao
import com.scamchickenwings.todoapp.data.local.dao.CategoryDao
import com.scamchickenwings.todoapp.data.local.dao.HabitBreakDao
import com.scamchickenwings.todoapp.data.local.dao.HabitDao
import com.scamchickenwings.todoapp.data.local.dao.HabitLogDao
import com.scamchickenwings.todoapp.data.local.dao.HabitScheduleDao
import com.scamchickenwings.todoapp.data.local.dao.ReminderDao
import com.scamchickenwings.todoapp.data.local.dao.TodoDao
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity
import com.scamchickenwings.todoapp.data.local.entity.CategoryEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitBreakEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity

/**
 * On every schema change: bump version, add a Migration in data/local/migration and commit the new JSON file in app/schemas.
 * Do not use fallbackToDestructiveMigration, it would wipe the user's data.
 */
@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        HabitScheduleEntity::class,
        HabitBreakEntity::class,
        CategoryEntity::class,
        TodoEntity::class,
        ReminderEntity::class,
        CalendarEventEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun habitScheduleDao(): HabitScheduleDao
    abstract fun habitBreakDao(): HabitBreakDao
    abstract fun categoryDao(): CategoryDao
    abstract fun todoDao(): TodoDao
    abstract fun reminderDao(): ReminderDao
    abstract fun calendarEventDao(): CalendarEventDao

    companion object {
        const val NAME = "todoapp.db"

        /** Also the schema_version of a JSON backup (F08, F13). */
        const val VERSION = 5
    }
}
