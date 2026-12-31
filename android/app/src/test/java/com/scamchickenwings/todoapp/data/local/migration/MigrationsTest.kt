package com.scamchickenwings.todoapp.data.local.migration

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity
import com.scamchickenwings.todoapp.data.local.entity.CategoryEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitBreakEntity
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MigrationsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test fun `version 1 opens in the current version with its todos and triggers`() = openOld(1)

    @Test fun `version 2 opens in the current version with its todos and triggers`() = openOld(2)

    @Test fun `version 3 opens in the current version with its todos and triggers`() = openOld(3)

    @Test fun `version 4 opens in the current version with its todos and triggers`() = openOld(4)

    private fun openOld(version: Int) = runBlocking {
        createVersion(version)

        // Opening checks the migrated tables against the entities, and throws when they differ
        val db = Room.databaseBuilder(context, AppDatabase::class.java, NAME)
            .addCallback(CheckConstraints)
            .addMigrations(*Migrations.ALL)
            .build()

        val todo = db.todoDao().getAll().single()
        assertEquals("Buy milk", todo.title)
        assertNull(todo.endTime)
        val timed = todo.copy(dueDate = LocalDate.of(2026, 12, 25), dueTime = LocalTime.of(8, 0))
        db.todoDao().update(timed.copy(endTime = LocalTime.of(9, 0)))
        // The old trigger knows nothing about end_time, so this shows it was replaced
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.todoDao().update(timed.copy(endTime = LocalTime.of(7, 0))) }
        }
        db.calendarEventDao().insert(CalendarEventEntity(todoId = 1, googleEventId = "a"))
        assertEquals("a", db.calendarEventDao().getForTodos().single().googleEventId)
        val categoryId = db.categoryDao().insert(CategoryEntity(name = "Trip", createdAt = 1, updatedAt = 1))
        db.todoDao().update(todo.copy(categoryId = categoryId))
        db.categoryDao().deleteById(categoryId)
        assertNull("deleting a category keeps its todos", db.todoDao().getAll().single().categoryId)
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.categoryDao().insert(CategoryEntity(name = " ", createdAt = 1, updatedAt = 1)) }
        }
        // Version 5: habit times (G08) and breaks (G03), each with its rule.
        val habit = db.habitDao().getAll().single()
        assertEquals("Read", habit.name)
        assertNull(habit.startTime)
        db.habitDao().update(habit.copy(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(9, 0)))
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.habitDao().update(habit.copy(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(8, 0))) }
        }
        val rest = HabitBreakEntity(startDate = LocalDate.of(2027, 2, 5), endDate = LocalDate.of(2027, 2, 10), createdAt = 1)
        db.habitBreakDao().insert(rest)
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.habitBreakDao().insert(rest.copy(endDate = LocalDate.of(2027, 2, 4))) }
        }
        val triggers = db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND tbl_name = 'calendar_events'")
            .use { it.moveToFirst(); it.getInt(0) }
        assertEquals(2, triggers)
        db.close()
    }

    /** From the exported schema, so it is the database that users of that version have. */
    private fun createVersion(version: Int) {
        val schema = Json.parseToJsonElement(File("schemas/${AppDatabase::class.java.name}/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                run(entity.getValue("createSql").jsonPrimitive.content)
                entity["indices"]?.jsonArray?.forEach { run(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
                if (table == "todos" && version < 3) OLD_TODOS_TRIGGERS.forEach(db::execSQL)
                else if (table == "habits") OLD_HABITS_TRIGGERS.forEach(db::execSQL)
                else CheckConstraints.statementsFor(table).forEach(db::execSQL)
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO todos (title, title_search, created_at, updated_at) VALUES ('Buy milk', 'buy milk', 1, 1)")
            db.execSQL(
                "INSERT INTO habits (name, icon, color, days_mask, start_date, is_archived, sort_order, target_count, created_at, " +
                    "updated_at) VALUES ('Read', 'star', '#FF5C93', 127, '2026-12-01', 0, 0, 1, 1, 1)",
            )
            db.version = version
        }
    }

    private companion object {
        const val NAME = "migration-test.db"

        /** Part of the rule that versions 1 and 2 had, before end_time. */
        val OLD_TODOS_TRIGGERS = oldTriggers("todos", "trim(NEW.title) <> ''")

        /** The same for versions 1 to 4, before habits had a time. */
        val OLD_HABITS_TRIGGERS = oldTriggers("habits", "trim(NEW.name) <> ''")

        private fun oldTriggers(table: String, rule: String) = listOf("INSERT", "UPDATE").map { op ->
            "CREATE TRIGGER ${table}_check_${op.lowercase()} BEFORE $op ON $table WHEN NOT ($rule) " +
                "BEGIN SELECT RAISE(ABORT, 'CHECK failed on $table'); END"
        }
    }
}
