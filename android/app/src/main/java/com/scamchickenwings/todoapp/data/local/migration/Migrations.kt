package com.scamchickenwings.todoapp.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints

/** One entry per schema version. The SQL must match the exported schema in app/schemas. */
object Migrations {
    /** Adds calendar_events (G07). */
    private val FROM_1_TO_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `calendar_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habit_id` INTEGER, `todo_id` INTEGER, `google_event_id` TEXT NOT NULL, `sent_content` TEXT)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_calendar_events_todo_id` ON `calendar_events` (`todo_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_habit_id` ON `calendar_events` (`habit_id`)")
            CheckConstraints.statementsFor("calendar_events").forEach(db::execSQL)
        }
    }

    /** Adds todos.end_time (B07). The triggers are made again because the CHECK now covers it. */
    private val FROM_2_TO_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `todos` ADD COLUMN `end_time` TEXT")
            db.execSQL("DROP TRIGGER IF EXISTS todos_check_insert")
            db.execSQL("DROP TRIGGER IF EXISTS todos_check_update")
            CheckConstraints.statementsFor("todos").forEach(db::execSQL)
        }
    }

    /** Adds categories and todos.category_id (B14, B15). The CHECK on todos stays the same. */
    private val FROM_3_TO_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `icon` TEXT NOT NULL DEFAULT 'star', `sort_order` INTEGER NOT NULL DEFAULT 0, " +
                    "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)",
            )
            CheckConstraints.statementsFor("categories").forEach(db::execSQL)
            db.execSQL(
                "ALTER TABLE `todos` ADD COLUMN `category_id` INTEGER " +
                    "REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_todos_category_id` ON `todos` (`category_id`)")
        }
    }

    val ALL: Array<Migration> = arrayOf(FROM_1_TO_2, FROM_2_TO_3, FROM_3_TO_4)
}
