package com.scamchickenwings.todoapp.ui.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.reminder.ReminderPermissions
import com.scamchickenwings.todoapp.reminder.ReminderSync
import com.scamchickenwings.todoapp.ui.dataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Whether reminders can reach the user: the app's master switch (D05) and the phone's two permissions. */
data class ReminderStatus(
    val remindersOn: Boolean,
    /** D06 */
    val notificationsAllowed: Boolean,
    /** D10 */
    val exactAlarmsAllowed: Boolean,
)

/** For S13, and for the notice under a form's reminder switch (S08, S11). */
@HiltViewModel
class ReminderStatusViewModel
@Inject
constructor(
    private val permissions: ReminderPermissions,
    private val settings: SettingsRepository,
    private val reminders: ReminderSync,
) : ViewModel() {
    private val allowed = MutableStateFlow(read())

    /** Null until the settings are read, so nothing flashes on the wrong value. */
    val status: StateFlow<ReminderStatus?> =
        combine(settings.settings, allowed) { saved, (notifications, exactAlarms) ->
            ReminderStatus(saved.notificationsEnabled, notifications, exactAlarms)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** F04: on every resume, because Android tells the app nothing about a change in its settings. */
    fun recheck() {
        val before = allowed.value
        allowed.value = read()
        // D15: alarms already set stay inexact until they are set again.
        if (!before.second && allowed.value.second) viewModelScope.launch { dataCall(Unit) { reminders.refreshAll() } }
    }

    fun setRemindersOn(on: Boolean) {
        viewModelScope.launch { dataCall(Unit) { settings.setNotificationsEnabled(on) } }
    }

    private fun read() = permissions.notificationsAllowed() to permissions.exactAlarmsAllowed()
}
