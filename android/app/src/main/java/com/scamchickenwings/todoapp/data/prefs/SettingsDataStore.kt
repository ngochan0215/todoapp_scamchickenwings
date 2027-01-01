package com.scamchickenwings.todoapp.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.scamchickenwings.todoapp.core.time.DateTimeText
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.CalendarLink
import com.scamchickenwings.todoapp.domain.model.CalendarProblem
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/** Reads and writes the settings keys in section 5. Corrupt or missing values fall back to defaults instead of crashing the app. */
@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<Settings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }

    /** G06: kept apart from [settings] because it is a connection, not a preference, and is never exported. */
    val calendarLink: Flow<CalendarLink> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map {
            CalendarLink(
                enabled = it[CALENDAR_ENABLED] ?: false,
                calendarId = it[CALENDAR_ID],
                problem = it[CALENDAR_PROBLEM].toEnumOrNull<CalendarProblem>(),
                lastSyncedAt = it[CALENDAR_SYNCED_AT],
            )
        }
        .distinctUntilChanged()

    suspend fun setCalendarLink(link: CalendarLink) = set {
        it[CALENDAR_ENABLED] = link.enabled
        it.putOrRemove(CALENDAR_ID, link.calendarId)
        it.putOrRemove(CALENDAR_PROBLEM, link.problem?.name)
        it.putOrRemove(CALENDAR_SYNCED_AT, link.lastSyncedAt)
    }

    /**
     * G08: also show habits in Google Calendar. Apart from [calendarLink], because a sync that is under
     * way writes that one back when it ends.
     */
    val calendarHabits: Flow<Boolean> = preference { it[CALENDAR_HABITS] ?: false }

    suspend fun setCalendarHabits(on: Boolean) = set { it[CALENDAR_HABITS] = on }

    /** G04: the timer, so it goes on when Android stops the app. */
    val focusSession: Flow<FocusSession?> = preference { saved ->
        saved[FOCUS_SESSION]?.let { runCatching { Json.decodeFromString(FocusSession.serializer(), it) }.getOrNull() }
    }

    suspend fun setFocusSession(session: FocusSession?) = set {
        it.putOrRemove(FOCUS_SESSION, session?.let { value -> Json.encodeToString(FocusSession.serializer(), value) })
    }

    /** H01: the user knows that goals are sent to an AI service. */
    val planNoticeAccepted: Flow<Boolean> = preference { it[PLAN_NOTICE_ACCEPTED] ?: false }

    suspend fun setPlanNoticeAccepted() = set { it[PLAN_NOTICE_ACCEPTED] = true }

    /** H05: a random id the server counts the daily plans by. Made at the first plan; says nothing about the phone. */
    suspend fun plannerDeviceId(): String =
        dataStore.edit { if (it[PLANNER_DEVICE_ID] == null) it[PLANNER_DEVICE_ID] = UUID.randomUUID().toString() }[PLANNER_DEVICE_ID]!!

    private fun <T> preference(read: (Preferences) -> T): Flow<T> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map(read)
        .distinctUntilChanged()

    /** F13: the settings a backup holds, in one write. */
    suspend fun setPreferences(settings: Settings) = set {
        it[THEME_MODE] = settings.themeMode.name
        it[STYLE] = settings.style.name
        it[NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
        it.putOrRemove(DEFAULT_REMIND_TIME, settings.defaultRemindTime?.let(DateTimeText::formatTime))
        it[WEEK_START_DAY] = settings.weekStartDay.value
        it[DEMO_DATA_LOADED] = settings.demoDataLoaded
    }

    suspend fun setThemeMode(mode: ThemeMode) = set { it[THEME_MODE] = mode.name }

    suspend fun setStyle(style: AppStyle) = set { it[STYLE] = style.name }

    suspend fun setNotificationsEnabled(enabled: Boolean) = set { it[NOTIFICATIONS_ENABLED] = enabled }

    suspend fun setDefaultRemindTime(time: LocalTime?) = set {
        if (time == null) it.remove(DEFAULT_REMIND_TIME) else it[DEFAULT_REMIND_TIME] = DateTimeText.formatTime(time)
    }

    suspend fun setWeekStartDay(day: DayOfWeek) = set { it[WEEK_START_DAY] = day.value }

    suspend fun setDemoDataLoaded(loaded: Boolean) = set { it[DEMO_DATA_LOADED] = loaded }

    suspend fun setLastReconcileDate(date: LocalDate) = set { it[LAST_RECONCILE_DATE] = DateTimeText.formatDate(date) }

    /** G01; null takes the key away again (Undo of the first tear-off). */
    suspend fun setLastTornDate(date: LocalDate?) = set {
        if (date == null) it.remove(LAST_TORN_DATE) else it[LAST_TORN_DATE] = DateTimeText.formatDate(date)
    }

    suspend fun setLastExport(atMillis: Long, format: ExportFormat) = set {
        it[LAST_EXPORT_AT] = atMillis
        it[LAST_EXPORT_FORMAT] = format.name
    }

    /** Delete all data (P10): clears every key, including demo_data_loaded. */
    suspend fun clear() = set { it.clear() }

    private fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private suspend fun set(block: (MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private fun Preferences.toSettings(): Settings {
        val defaults = Settings()
        return Settings(
            themeMode = this[THEME_MODE].toEnumOrNull<ThemeMode>() ?: defaults.themeMode,
            style = this[STYLE].toEnumOrNull<AppStyle>() ?: defaults.style,
            notificationsEnabled = this[NOTIFICATIONS_ENABLED] ?: defaults.notificationsEnabled,
            defaultRemindTime = this[DEFAULT_REMIND_TIME]?.let { runCatching { DateTimeText.parseTime(it) }.getOrNull() },
            weekStartDay = this[WEEK_START_DAY]?.takeIf { it in 1..7 }?.let(DayOfWeek::of) ?: defaults.weekStartDay,
            demoDataLoaded = this[DEMO_DATA_LOADED] ?: defaults.demoDataLoaded,
            lastReconcileDate = this[LAST_RECONCILE_DATE]?.let { runCatching { DateTimeText.parseDate(it) }.getOrNull() },
            lastExportAt = this[LAST_EXPORT_AT],
            lastExportFormat = this[LAST_EXPORT_FORMAT].toEnumOrNull<ExportFormat>(),
            lastTornDate = this[LAST_TORN_DATE]?.let { runCatching { DateTimeText.parseDate(it) }.getOrNull() },
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrNull(): T? =
        this?.let { name -> enumValues<T>().firstOrNull { it.name == name } }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STYLE = stringPreferencesKey("style")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_REMIND_TIME = stringPreferencesKey("default_remind_time")
        val WEEK_START_DAY = intPreferencesKey("week_start_day")
        val DEMO_DATA_LOADED = booleanPreferencesKey("demo_data_loaded")
        val LAST_RECONCILE_DATE = stringPreferencesKey("last_reconcile_date")
        val LAST_EXPORT_AT = longPreferencesKey("last_export_at")
        val LAST_EXPORT_FORMAT = stringPreferencesKey("last_export_format")
        val LAST_TORN_DATE = stringPreferencesKey("last_torn_date")
        val CALENDAR_ENABLED = booleanPreferencesKey("calendar_enabled")
        val CALENDAR_ID = stringPreferencesKey("calendar_id")
        val CALENDAR_PROBLEM = stringPreferencesKey("calendar_problem")
        val CALENDAR_HABITS = booleanPreferencesKey("calendar_habits")
        val FOCUS_SESSION = stringPreferencesKey("focus_session")
        val PLAN_NOTICE_ACCEPTED = booleanPreferencesKey("plan_notice_accepted")
        val PLANNER_DEVICE_ID = stringPreferencesKey("planner_device_id")
        val CALENDAR_SYNCED_AT = longPreferencesKey("calendar_synced_at")
    }
}
