package com.scamchickenwings.todoapp.ui.habit.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.ReminderRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.keepForm
import com.scamchickenwings.todoapp.ui.navigation.HabitEditRoute
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HabitEditState(
    val isNew: Boolean,
    val today: LocalDate,
    val loading: Boolean,
    val form: HabitForm,
    val initial: HabitForm,
    /** Errors only the repository can find (START_DATE_AFTER_CHECK_IN), until the date changes. */
    val saveErrors: Set<HabitError> = emptySet(),
    /** Errors stay hidden until the first Save, then follow every change. */
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val notFound: Boolean = false,
    /** F12: the form could not be read; "Try again" does it afresh. */
    val loadFailed: Boolean = false,
    /** F12: the database did not take it. What was typed is still in the form. */
    val saveFailed: Boolean = false,
    /** The saved start date; null for a new habit. */
    val savedStartDate: LocalDate? = null,
    val todayCheckedIn: Boolean = false,
    /** The first weekday chip, from the week start setting. */
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    /** D01: the time a new reminder starts with. */
    val defaultRemindTime: LocalTime = Settings.FALLBACK_REMIND_TIME,
) {
    val dirty: Boolean get() = form != initial

    val errors: Set<HabitError> get() = form.toDraft().validate(today, savedStartDate) + saveErrors

    val fieldErrors: Map<FormField, HabitError> get() = if (showErrors) errors.byField() else emptyMap()

    /** The first day the date picker offers: today, or the saved start date if that is earlier. */
    val earliestStart: LocalDate get() = savedStartDate?.let { minOf(it, today) } ?: today

    /** A04: today keeps its check-in, but the new days leave today out. */
    val warnTodayUnscheduled: Boolean
        get() = todayCheckedIn && !DaysMask.contains(form.daysMask, today.dayOfWeek)
}

/** The form may have been open past midnight: a new habit nobody picked a start date for starts on [day]. */
private fun HabitEditState.onDay(day: LocalDate): HabitEditState = when {
    day == today -> this
    isNew && form.startDate == initial.startDate ->
        copy(today = day, form = form.copy(startDate = day), initial = initial.copy(startDate = day))
    else -> copy(today = day)
}

/** S08 for A01 (new habit) and A04 (edit), with A06 days, the D01 reminder and F06 field errors. */
@HiltViewModel
class HabitEditViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HabitRepository,
    private val reminders: ReminderRepository,
    settings: SettingsRepository,
    private val todayProvider: TodayProvider,
) : ViewModel() {
    private val habitId: Long? = savedStateHandle.toRoute<HabitEditRoute>().habitId

    /** What was typed before Android stopped the app in the background. */
    private val kept: HabitForm? =
        savedStateHandle.keepForm(HabitForm::class.java) { state.value.let { if (it.dirty) it.form else null } }

    private val _state: MutableStateFlow<HabitEditState>
    val state: StateFlow<HabitEditState>

    init {
        val today = todayProvider.today()
        val blank = HabitForm(startDate = today)
        // Kept overnight, a new habit can no longer start on the day it was typed.
        val form = kept?.let { it.copy(startDate = maxOf(it.startDate, today)) } ?: blank
        _state = MutableStateFlow(
            HabitEditState(isNew = habitId == null, today = today, loading = habitId != null, form = form, initial = blank),
        )
        state = _state.asStateFlow()
        if (habitId != null) load(habitId, today)
        viewModelScope.launch {
            val saved = settings.settings.first()
            _state.update { it.copy(weekStart = saved.weekStartDay, defaultRemindTime = saved.remindTimeOrDefault) }
        }
    }

    private fun load(id: Long, today: LocalDate) {
        viewModelScope.launch {
            val read = dataCall(failed = false) {
                val habit = repository.observeHabit(id).first()
                if (habit == null) {
                    _state.update { it.copy(loading = false, notFound = true) }
                    return@dataCall true
                }
                val checkedIn = repository.observeLogsOn(today).first()
                    .any { it.habitId == id && it.status == HabitLogStatus.DONE }
                val form = HabitForm.from(habit, reminders.observeForHabit(id).first())
                _state.update {
                    it.copy(
                        loading = false, form = kept ?: form, initial = form,
                        savedStartDate = habit.startDate, todayCheckedIn = checkedIn,
                    )
                }
                true
            }
            if (!read) _state.update { it.copy(loadFailed = true) }
        }
    }

    fun retry() {
        _state.update { it.copy(loadFailed = false) }
        if (habitId != null) load(habitId, todayProvider.today())
    }

    fun setName(value: String) = edit { copy(name = value) }
    fun setDescription(value: String) = edit { copy(description = value) }
    fun setIcon(value: HabitIcon) = edit { copy(icon = value) }
    fun setColor(value: StickerColor) = edit { copy(color = value) }
    fun setEveryDay(value: Boolean) = edit { copy(everyDay = value) }
    fun toggleDay(day: DayOfWeek) = edit { toggleDay(day) }
    fun setTargetCount(value: Int) = edit { copy(targetCount = value.coerceIn(1, HabitDraft.MAX_TARGET_COUNT)) }

    fun setStartTime(value: LocalTime?) = edit { withStartTime(value) }
    fun setEndTime(value: LocalTime?) = edit { copy(endTime = value) }

    fun setReminderOn(value: Boolean) {
        _state.update { it.copy(form = it.form.withReminderOn(value, it.defaultRemindTime, it.initial.reminder)) }
    }

    fun setReminderTime(value: LocalTime) = edit { withReminderTime(value) }

    fun setStartDate(value: LocalDate) {
        _state.update { it.copy(form = it.form.copy(startDate = value), saveErrors = emptySet()) }
    }

    private fun edit(change: HabitForm.() -> HabitForm) {
        _state.update { it.copy(form = it.form.change()) }
    }

    fun save() {
        if (_state.value.let { it.saving || it.loading }) return
        _state.update { it.onDay(todayProvider.today()) }
        val current = _state.value
        if (current.errors.isNotEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true, showErrors = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                val draft = current.form.toDraft()
                val saved = dataCall(failed = false) {
                    if (habitId == null) repository.create(draft) else repository.update(habitId, draft)
                    true
                }
                _state.update { it.copy(saving = false, saved = saved, saveFailed = !saved) }
            } catch (e: HabitRuleException) {
                _state.update {
                    it.copy(
                        saving = false,
                        notFound = HabitError.NOT_FOUND in e.errors,
                        saveErrors = e.errors - HabitError.NOT_FOUND,
                    )
                }
            }
        }
    }
}
