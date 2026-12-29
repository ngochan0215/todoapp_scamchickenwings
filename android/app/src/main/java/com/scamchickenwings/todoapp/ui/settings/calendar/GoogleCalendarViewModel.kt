package com.scamchickenwings.todoapp.ui.settings.calendar

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.calendar.AccessResult
import com.scamchickenwings.todoapp.data.repository.CalendarRepository
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.ui.dataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [status] is null until it is read. [busy] while connecting or disconnecting, so nothing starts twice. */
data class GoogleCalendarUiState(val status: CalendarStatus? = null, val busy: Boolean = false)

sealed interface GoogleCalendarEvent {
    data class AskConsent(val consent: PendingIntent) : GoogleCalendarEvent
    data object ConnectFailed : GoogleCalendarEvent
    data object DisconnectFailed : GoogleCalendarEvent
}

/** S17 (G06). */
@HiltViewModel
class GoogleCalendarViewModel @Inject constructor(private val repository: CalendarRepository) : ViewModel() {
    private val busy = MutableStateFlow(false)

    val state: StateFlow<GoogleCalendarUiState> =
        combine(repository.status, busy, ::GoogleCalendarUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoogleCalendarUiState())

    private val _events = Channel<GoogleCalendarEvent>(Channel.BUFFERED)
    val events: Flow<GoogleCalendarEvent> = _events.receiveAsFlow()

    /** [calendarName] is the calendar's title in Google Calendar. */
    fun connect(calendarName: String) = whenFree(GoogleCalendarEvent.ConnectFailed) {
        onAccess(repository.requestAccess(), calendarName)
    }

    fun onConsent(data: Intent?, calendarName: String) =
        whenFree(GoogleCalendarEvent.ConnectFailed) { onAccess(repository.readConsent(data), calendarName) }

    fun retry() {
        viewModelScope.launch { dataCall(Unit) { repository.retry() } }
    }

    /** G08 */
    fun setHabitsShown(on: Boolean) {
        viewModelScope.launch { dataCall(Unit) { repository.setHabitsShown(on) } }
    }

    fun disconnect(deleteCalendar: Boolean) = whenFree(GoogleCalendarEvent.DisconnectFailed) {
        if (!repository.disconnect(deleteCalendar)) _events.send(GoogleCalendarEvent.DisconnectFailed)
    }

    private suspend fun onAccess(result: AccessResult, calendarName: String) {
        when (result) {
            is AccessResult.Granted ->
                if (!repository.connect(result, calendarName)) _events.send(GoogleCalendarEvent.ConnectFailed)
            is AccessResult.NeedsConsent -> _events.send(GoogleCalendarEvent.AskConsent(result.consent))
            AccessResult.Cancelled -> Unit
            AccessResult.Failed -> _events.send(GoogleCalendarEvent.ConnectFailed)
        }
    }

    /** [failure] is sent when the database fails on the way (F12). */
    private fun whenFree(failure: GoogleCalendarEvent, block: suspend () -> Unit) {
        if (!busy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                if (!dataCall(failed = false) { block(); true }) _events.send(failure)
            } finally {
                busy.value = false
            }
        }
    }
}
