package com.scamchickenwings.todoapp.domain.model

/** The connection to Google Calendar (G06). Off until the user connects. */
data class CalendarLink(
    val enabled: Boolean = false,
    /** The "Todo App" calendar. Kept after disconnecting without deleting it, so reconnecting reuses it. */
    val calendarId: String? = null,
    /** Why the last sync failed; null when it worked. */
    val problem: CalendarProblem? = null,
    val lastSyncedAt: Long? = null,
)

enum class CalendarProblem {
    /** Google wants the user to allow access again. */
    PERMISSION,

    /** The user deleted the "Todo App" calendar in Google Calendar. */
    CALENDAR_DELETED,

    /** Google could not be reached or refused the change. */
    FAILED,
}

/** What S17 shows about the connection. */
sealed interface CalendarStatus {
    data object NotConnected : CalendarStatus

    data class Connected(
        val activity: CalendarActivity,
        val problem: CalendarProblem?,
        val lastSyncedAt: Long?,
        /** G08: habits with a time are shown too. */
        val habits: Boolean = false,
    ) : CalendarStatus
}

/** [OFFLINE]: changes are waiting for a network. */
enum class CalendarActivity { IDLE, SYNCING, OFFLINE }
