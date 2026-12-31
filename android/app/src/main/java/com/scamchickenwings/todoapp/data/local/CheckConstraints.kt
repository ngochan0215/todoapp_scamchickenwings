package com.scamchickenwings.todoapp.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room does not support CHECK in @Entity, so the CHECK constraints are created as
 * BEFORE INSERT / BEFORE UPDATE triggers. Repositories still validate first to give clear errors; triggers are the last line of defense.
 *
 * A migration that recreates a table (CREATE new, copy data, DROP old) also loses that table's triggers: re-run [statementsFor] for that table in the Migration.
 */
object CheckConstraints : RoomDatabase.Callback() {

    private val rules: Map<String, String> = mapOf(
        "habits" to """
            trim(NEW.name) <> ''
            AND NEW.days_mask BETWEEN 1 AND 127
            AND NEW.target_count >= 1
            AND (NEW.end_time IS NULL OR (NEW.start_time IS NOT NULL AND NEW.end_time > NEW.start_time))
        """,
        "habit_breaks" to """
            NEW.end_date >= NEW.start_date
        """,
        "habit_logs" to """
            (NEW.status = 1 AND NEW.count >= 1) OR (NEW.status = 2 AND NEW.count = 0)
        """,
        "habit_schedules" to """
            NEW.days_mask BETWEEN 1 AND 127
            AND NEW.target_count >= 1
        """,
        "categories" to """
            trim(NEW.name) <> ''
            AND length(NEW.name) <= 50
        """,
        "todos" to """
            trim(NEW.title) <> ''
            AND NEW.priority BETWEEN 0 AND 2
            AND (NEW.due_time IS NULL OR NEW.due_date IS NOT NULL)
            AND (NEW.end_time IS NULL OR (NEW.due_time IS NOT NULL AND NEW.end_time > NEW.due_time))
            AND (NEW.repeat_days_mask IS NULL OR (NEW.repeat_days_mask BETWEEN 1 AND 127 AND NEW.due_date IS NOT NULL))
            AND ((NEW.is_done = 0 AND NEW.done_at IS NULL) OR (NEW.is_done = 1 AND NEW.done_at IS NOT NULL))
        """,
        "reminders" to """
            (NEW.habit_id IS NULL) <> (NEW.todo_id IS NULL)
        """,
        "calendar_events" to """
            (NEW.habit_id IS NULL) <> (NEW.todo_id IS NULL)
        """,
    )

    fun statementsFor(table: String): List<String> {
        val condition = rules.getValue(table).trimIndent().replace('\n', ' ')
        return listOf("INSERT", "UPDATE").map { op ->
            "CREATE TRIGGER IF NOT EXISTS ${table}_check_${op.lowercase()} BEFORE $op ON $table " +
                "WHEN NOT ($condition) BEGIN SELECT RAISE(ABORT, 'CHECK failed on $table'); END"
        }
    }

    val allStatements: List<String> get() = rules.keys.flatMap(::statementsFor)

    override fun onCreate(db: SupportSQLiteDatabase) {
        allStatements.forEach(db::execSQL)
    }
}
