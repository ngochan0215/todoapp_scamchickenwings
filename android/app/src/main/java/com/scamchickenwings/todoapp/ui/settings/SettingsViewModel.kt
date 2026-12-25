package com.scamchickenwings.todoapp.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.repository.CalendarRepository
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** S06. [calendar] is null until it is read. */
@HiltViewModel
class SettingsViewModel @Inject constructor(calendarRepository: CalendarRepository) : ViewModel() {
    val calendar: StateFlow<CalendarStatus?> =
        calendarRepository.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
