package com.scamchickenwings.todoapp.data.export

import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.BackupException
import com.scamchickenwings.todoapp.domain.model.BackupSummary
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.core.time.DateTimeText
import java.time.DayOfWeek
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * A JSON backup (F08, F13): the rows of every table by column name, and the settings that are the
 * user's own choice. The Google Calendar connection is not in it, because it belongs to a phone and
 * an account.
 */
@Serializable
data class BackupFile(
    val app: String = APP,
    /** The database version it was made with ([com.scamchickenwings.todoapp.data.local.AppDatabase.VERSION]). */
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("exported_at") val exportedAt: String,
    val settings: BackupSettings = BackupSettings(),
    val tables: Map<String, List<JsonObject>>,
) {
    val summary: BackupSummary
        get() = BackupSummary(
            habits = tables["habits"].orEmpty().size,
            todos = tables["todos"].orEmpty().size,
            categories = tables["categories"].orEmpty().size,
            exportedAt = runCatching { Instant.parse(exportedAt) }.getOrNull(),
        )

    fun toJson(): String = FORMAT.encodeToString(serializer(), this)

    companion object {
        const val APP = "todoapp"

        private val FORMAT = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        /** Checks what can be known without the database. [maxVersion] is the newest version this app can read. */
        fun fromJson(text: String, maxVersion: Int): BackupFile {
            val root = try {
                FORMAT.parseToJsonElement(text.removePrefix("\uFEFF")) as? JsonObject
            } catch (e: SerializationException) {
                // A backup cut short, by a copy that stopped halfway, still starts like one.
                val error = if (APP_MARK.containsMatchIn(text.take(200))) BackupError.DAMAGED else BackupError.NOT_A_BACKUP
                throw BackupException(error, e)
            }
            val version = (root?.get("schema_version") as? JsonPrimitive)?.intOrNull
            if (root == null || version == null || root["app"] != JsonPrimitive(APP)) {
                throw BackupException(BackupError.NOT_A_BACKUP)
            }
            if (version > maxVersion) throw BackupException(BackupError.NEWER_VERSION)
            return decode(root)
        }

        private fun decode(root: JsonElement): BackupFile = try {
            FORMAT.decodeFromJsonElement(serializer(), root)
        } catch (e: IllegalArgumentException) { // SerializationException is one
            throw BackupException(BackupError.DAMAGED, e)
        }

        private val APP_MARK = Regex("\"app\"\\s*:\\s*\"$APP\"")
    }
}

@Serializable
data class BackupSettings(
    @SerialName("theme_mode") val themeMode: String? = null,
    @SerialName("style") val style: String? = null,
    @SerialName("notifications_enabled") val notificationsEnabled: Boolean? = null,
    @SerialName("default_remind_time") val defaultRemindTime: String? = null,
    @SerialName("week_start_day") val weekStartDay: Int? = null,
    /** So Settings still warns before a second copy of the demo data (F09). */
    @SerialName("demo_data_loaded") val demoDataLoaded: Boolean? = null,
) {
    /** Values that make no sense fall back to the defaults, as in SettingsDataStore. */
    fun toSettings(): Settings {
        val defaults = Settings()
        return Settings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeMode } ?: defaults.themeMode,
            style = AppStyle.entries.firstOrNull { it.name == style } ?: defaults.style,
            notificationsEnabled = notificationsEnabled ?: defaults.notificationsEnabled,
            defaultRemindTime = defaultRemindTime?.let { runCatching { DateTimeText.parseTime(it) }.getOrNull() },
            weekStartDay = weekStartDay?.takeIf { it in 1..7 }?.let(DayOfWeek::of) ?: defaults.weekStartDay,
            demoDataLoaded = demoDataLoaded ?: defaults.demoDataLoaded,
        )
    }

    companion object {
        fun of(settings: Settings) = BackupSettings(
            themeMode = settings.themeMode.name,
            style = settings.style.name,
            notificationsEnabled = settings.notificationsEnabled,
            defaultRemindTime = settings.defaultRemindTime?.let(DateTimeText::formatTime),
            weekStartDay = settings.weekStartDay.value,
            demoDataLoaded = settings.demoDataLoaded,
        )
    }
}
