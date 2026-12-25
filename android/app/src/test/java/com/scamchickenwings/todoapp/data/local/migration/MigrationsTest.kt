package com.scamchickenwings.todoapp.data.local.migration

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MigrationsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test fun `version 1 opens in the current version with its todos and triggers`() = runBlocking {
        createVersion1()

        // Opening checks the migrated tables against the entities, and throws when they differ
        val db = Room.databaseBuilder(context, AppDatabase::class.java, NAME)
            .addCallback(CheckConstraints)
            .addMigrations(*Migrations.ALL)
            .build()

        assertEquals("Buy milk", db.todoDao().getAll().single().title)
        db.calendarEventDao().insert(CalendarEventEntity(todoId = 1, googleEventId = "a"))
        assertEquals("a", db.calendarEventDao().getForTodos().single().googleEventId)
        val triggers = db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND tbl_name = 'calendar_events'")
            .use { it.moveToFirst(); it.getInt(0) }
        assertEquals(2, triggers)
        db.close()
    }

    /** From the exported schema, so it is the database that users of version 1 have. */
    private fun createVersion1() {
        val schema = Json.parseToJsonElement(File("schemas/${AppDatabase::class.java.name}/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                run(entity.getValue("createSql").jsonPrimitive.content)
                entity["indices"]?.jsonArray?.forEach { run(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
                CheckConstraints.statementsFor(table).forEach(db::execSQL)
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO todos (title, title_search, created_at, updated_at) VALUES ('Buy milk', 'buy milk', 1, 1)")
            db.version = 1
        }
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
