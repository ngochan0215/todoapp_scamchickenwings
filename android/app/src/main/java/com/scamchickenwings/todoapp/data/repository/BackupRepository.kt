package com.scamchickenwings.todoapp.data.repository

import android.content.ContentResolver
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import androidx.room.withTransaction
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.export.BackupFile
import com.scamchickenwings.todoapp.data.export.BackupSettings
import com.scamchickenwings.todoapp.data.export.Csv
import com.scamchickenwings.todoapp.data.export.TableRows
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupException
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.DateTimeException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * F08 and F13 (S14). JSON holds everything and can be read back; CSV is for a spreadsheet only. The
 * user picks the file, so no storage permission is needed.
 */
@Singleton
class BackupRepository
@Inject
constructor(
    @ApplicationContext context: Context,
    private val db: AppDatabase,
    private val store: SettingsDataStore,
    private val reminders: ReminderRepository,
    private val calendarSync: CalendarSyncScheduler,
    private val focus: FocusRepository,
    private val clock: Clock,
) {
    private val files: ContentResolver = context.contentResolver
    private val rows = TableRows(db)

    /** Writes to the file the user made; throws [BackupException] when it can't be written. */
    suspend fun export(target: Uri, format: ExportFormat) {
        withFile {
            // "wt" also cuts off what a longer, older file had left.
            val stream = files.openOutputStream(target, "wt") ?: throw FileNotFoundException()
            stream.use { write(it, format) }
        }
        store.setLastExport(clock.millis(), format)
    }

    internal suspend fun write(target: OutputStream, format: ExportFormat) {
        // One transaction, so a change made meanwhile is either in every table or in none.
        val tables = db.withTransaction { TableRows.TABLES.associateWith(rows::read) }
        when (format) {
            ExportFormat.JSON -> {
                val file = BackupFile(
                    schemaVersion = AppDatabase.VERSION,
                    exportedAt = clock.instant().toString(),
                    settings = BackupSettings.of(store.settings.first()),
                    tables = tables,
                )
                target.write(file.toJson().encodeToByteArray())
            }
            // One CSV per table, together in one zip so that the user picks a place once.
            ExportFormat.CSV -> ZipOutputStream(target).use { zip ->
                tables.forEach { (table, list) ->
                    zip.putNextEntry(ZipEntry("$table.csv"))
                    zip.write(Csv.of(list).encodeToByteArray())
                    zip.closeEntry()
                }
            }
        }
    }

    /** Reads and checks a chosen file without changing anything. */
    suspend fun open(source: Uri): BackupFile = withFile {
        val stream = files.openInputStream(source) ?: throw FileNotFoundException()
        read(stream.use { it.readAtMost(MAX_BYTES) } ?: throw BackupException(BackupError.NOT_A_BACKUP))
    }

    internal fun read(bytes: ByteArray): BackupFile = BackupFile.fromJson(bytes.decodeToString(), AppDatabase.VERSION)

    /**
     * Replaces everything with [backup], in one transaction: if any row is refused, the data stays as
     * it was and this throws [BackupException]. The alarms are then set for the new reminders.
     */
    suspend fun restore(backup: BackupFile) = withContext(NonCancellable) {
        val old = reminders.allIds()
        db.withTransaction {
            try {
                rows.deleteAll()
                TableRows.TABLES.forEach { rows.insert(it, backup.tables[it].orEmpty()) }
                requireReadable()
            } catch (e: SQLiteConstraintException) {
                throw BackupException(BackupError.DAMAGED, e)
            } catch (e: DateTimeException) {
                throw BackupException(BackupError.DAMAGED, e)
            }
        }
        store.setPreferences(backup.settings.toSettings())
        // Ids now belong to the rows of the backup, so a running timer would count for another habit (G04).
        focus.clear()
        old.forEach { reminders.cancel(it) }
        reminders.refreshAll()
        calendarSync.requestSync()
    }

    /** SQLite stores any text as a date; reading the rows as the app does finds the ones that are not. */
    private suspend fun requireReadable() {
        val habits = db.habitDao().getAll()
        val scheduled = db.habitScheduleDao().getAll().mapTo(HashSet()) { it.habitId }
        db.habitLogDao().getAll()
        db.habitBreakDao().getAll()
        db.todoDao().getAll()
        val reminderRows = db.reminderDao().getAll()
        val complete = habits.all { it.id in scheduled } && reminderRows.all { it.todoId == null || it.remindDate != null }
        if (!complete) throw BackupException(BackupError.DAMAGED)
    }

    /** A document can sit in any app (Drive, a file manager), so reading it can fail in several ways. */
    private suspend fun <T> withFile(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: IOException) {
            throw BackupException(BackupError.FILE_ACCESS, e)
        } catch (e: SecurityException) {
            throw BackupException(BackupError.FILE_ACCESS, e)
        }
    }

    /** Null when there is more than [limit]: a video picked by mistake must not fill the memory. */
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return out.toByteArray()
            out.write(buffer, 0, count)
            if (out.size() > limit) return null
        }
    }

    private companion object {
        /** Years of daily check-ins are well under this. */
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
