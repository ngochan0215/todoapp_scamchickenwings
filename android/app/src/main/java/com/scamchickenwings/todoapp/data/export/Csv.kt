package com.scamchickenwings.todoapp.data.export

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** F08: a table as CSV for a spreadsheet. */
internal object Csv {
    /** Tells Excel the file is UTF-8, which it needs for Vietnamese. */
    private const val BOM = "\uFEFF"
    private const val LINE_END = "\r\n"

    /** A cell that starts with one of these is run as a formula by spreadsheets. */
    private const val FORMULA_STARTS = "=+-@\t\r"

    fun of(rows: List<JsonObject>): String {
        val columns = rows.firstOrNull()?.keys.orEmpty()
        val lines = listOf(columns.joinToString(",")) +
            rows.map { row -> columns.joinToString(",") { cell(row.getValue(it) as JsonPrimitive) } }
        return BOM + lines.joinToString(LINE_END, postfix = LINE_END)
    }

    private fun cell(value: JsonPrimitive): String {
        if (value is JsonNull) return ""
        if (!value.isString) return value.content
        // A leading apostrophe keeps text such as "=1+1" as it was typed, instead of running it.
        val text = if (value.content.firstOrNull()?.let { it in FORMULA_STARTS } == true) "'" + value.content else value.content
        return if (text.any { it in ",\"\r\n" }) "\"" + text.replace("\"", "\"\"") + "\"" else text
    }
}
