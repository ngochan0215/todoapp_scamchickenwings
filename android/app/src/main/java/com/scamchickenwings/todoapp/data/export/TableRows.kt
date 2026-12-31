package com.scamchickenwings.todoapp.data.export

import android.database.Cursor
import com.scamchickenwings.todoapp.core.util.TextNormalizer
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * The user's tables as rows of column name to value. Going by name rather than through the entities
 * means every column is in a backup without listing it again, and a backup from an older version
 * still loads: a column it does not have gets its default. Call inside a transaction.
 */
internal class TableRows(private val db: AppDatabase) {
    private val sql get() = db.openHelper.writableDatabase

    fun read(table: String): List<JsonObject> {
        require(table in TABLES)
        return sql.query("SELECT * FROM `$table` ORDER BY id").use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toRow())
            }
        }
    }

    private fun Cursor.toRow() = JsonObject(
        columnNames.withIndex()
            .filterNot { it.value in WORKED_OUT }
            .associate { (index, name) ->
                name to when (getType(index)) {
                    Cursor.FIELD_TYPE_NULL -> JsonNull
                    Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(getLong(index))
                    else -> JsonPrimitive(getString(index))
                }
            },
    )

    fun deleteAll() = TABLES.asReversed().forEach { sql.execSQL("DELETE FROM `$it`") }

    /**
     * The database's own rules (NOT NULL, foreign keys, the CHECK triggers) reject broken rows. Column
     * names come from the database, never from the file.
     */
    fun insert(table: String, rows: List<JsonObject>) {
        require(table in TABLES)
        val columns = columnsOf(table)
        for (row in rows) {
            val used = columns.filter { it.name in row && it.name !in WORKED_OUT }.toMutableList()
            val values = used.mapTo(mutableListOf<Any?>()) { column -> column.read(row.getValue(column.name)) }
            if (table == "todos") {
                val title = (row["title"] as? JsonPrimitive)?.contentOrNull ?: throw damaged()
                used += columns.first { it.name == TITLE_SEARCH }
                values += TextNormalizer.normalize(title.trim())
            }
            if (used.isEmpty()) throw damaged()
            sql.execSQL(
                "INSERT INTO `$table` (${used.joinToString { "`${it.name}`" }}) VALUES (${used.joinToString { "?" }})",
                values.toTypedArray(),
            )
        }
    }

    private fun Column.read(value: JsonElement): Any? {
        val primitive = value as? JsonPrimitive ?: throw damaged()
        return when {
            primitive is JsonNull -> null
            isNumber -> primitive.longOrNull.takeUnless { primitive.isString } ?: throw damaged()
            else -> primitive.content.takeIf { primitive.isString } ?: throw damaged()
        }
    }

    private fun columnsOf(table: String): List<Column> =
        sql.query("PRAGMA table_info(`$table`)").use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            val type = cursor.getColumnIndexOrThrow("type")
            buildList {
                while (cursor.moveToNext()) add(Column(cursor.getString(name), cursor.getString(type) == "INTEGER"))
            }
        }

    private data class Column(val name: String, val isNumber: Boolean)

    private fun damaged() = BackupException(BackupError.DAMAGED)

    companion object {
        /** Parents before the rows that point at them. calendar_events is about this phone's connection only. */
        val TABLES = listOf("habits", "habit_schedules", "habit_logs", "habit_breaks", "categories", "todos", "reminders")

        private const val TITLE_SEARCH = "title_search"

        /** Not saved: the scheduler and the title give them again. */
        private val WORKED_OUT = setOf("next_trigger_at", TITLE_SEARCH)
    }
}
