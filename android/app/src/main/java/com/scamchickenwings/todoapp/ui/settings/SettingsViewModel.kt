package com.scamchickenwings.todoapp.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.CalendarRepository
import com.scamchickenwings.todoapp.data.repository.HabitBreakRepository
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.UserDataRepository
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.ui.dataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the snackbar on S06 says. */
enum class SettingsEvent { DEMO_LOADED, ALL_DELETED, CALENDAR_NOT_DELETED, FAILED }

/** S06 (F10). [calendar] and [settings] are null until they are read. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    calendarRepository: CalendarRepository,
    private val settingsRepository: SettingsRepository,
    private val languages: LanguageRepository,
    private val userData: UserDataRepository,
    breaks: HabitBreakRepository,
    ticker: TodayTicker,
) : ViewModel() {
    val calendar: StateFlow<CalendarStatus?> =
        calendarRepository.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<Settings?> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val language: StateFlow<AppLanguage> = languages.language

    /** G03: the break under way or ahead. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val habitBreak: StateFlow<HabitBreak?> =
        ticker.observe()
            .flatMapLatest { breaks.observeOpen(it) }
            // The row only says where things stand; the break screen shows a read that failed (F12).
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)

    /** Demo data is being added, or everything deleted: neither may start twice. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events: Flow<SettingsEvent> = _events.receiveAsFlow()

    fun setThemeMode(mode: ThemeMode) = run { settingsRepository.setThemeMode(mode); null }

    fun setStyle(style: AppStyle) = run { settingsRepository.setStyle(style); null }

    fun setLanguage(language: AppLanguage) = languages.set(language)

    fun setWeekStart(day: DayOfWeek) = run { settingsRepository.setWeekStartDay(day); null }

    fun setDefaultRemindTime(time: LocalTime) = run { settingsRepository.setDefaultRemindTime(time); null }

    /** P09 */
    fun loadDemoData() = runOnce {
        userData.loadDemoData()
        SettingsEvent.DEMO_LOADED
    }

    /** P10 */
    fun deleteAll(deleteCalendar: Boolean) = runOnce {
        if (userData.deleteAll(deleteCalendar)) SettingsEvent.ALL_DELETED else SettingsEvent.CALENDAR_NOT_DELETED
    }

    private fun runOnce(block: suspend () -> SettingsEvent?) {
        if (_busy.value) return
        _busy.value = true
        run {
            try {
                block()
            } finally {
                _busy.value = false
            }
        }
    }

    private fun run(block: suspend () -> SettingsEvent?) {
        viewModelScope.launch {
            dataCall(failed = SettingsEvent.FAILED, block)?.let { _events.send(it) }
        }
    }
}
