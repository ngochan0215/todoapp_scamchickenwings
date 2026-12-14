package com.scamchickenwings.todoapp.ui.habit.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.monthGrid
import com.scamchickenwings.todoapp.ui.habit.monthRange
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.navigation.HabitDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HabitDetailState {
    data object Loading : HabitDetailState
    data object Failed : HabitDetailState

    /** The habit no longer exists: it was just deleted, or the link was stale. The screen closes. */
    data object Gone : HabitDetailState

    data class Loaded(
        val habit: Habit,
        val today: LocalDate,
        val stamp: StampState,
        /** When today was checked in, in epoch ms; null when it wasn't. */
        val checkedInAt: Long?,
        val month: YearMonth,
        val weeks: List<List<WeekDay?>>,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
    ) : HabitDetailState
}

/** S07: one habit, today's check-in (A07, A08), its month calendar (A11) and delete (A05). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HabitRepository,
    todayProvider: TodayProvider,
) : ViewModel() {
    private val habitId = savedStateHandle.toRoute<HabitDetailRoute>().habitId

    // Read once, like S03: no midnight roll-over until F11.
    private val today = todayProvider.today()

    // Settings.weekStartDay has no repository yet (F03), so the default Monday is used.
    private val weekStart = Settings().weekStartDay

    private val month = MutableStateFlow(YearMonth.from(today))

    private val monthLogs =
        month.flatMapLatest { m ->
            repository.observeLogsBetween(m.atDay(1), m.atEndOfMonth()).map { logs ->
                m to logs.filter { it.habitId == habitId }
            }
        }

    val state: StateFlow<HabitDetailState> =
        combine(repository.observeHabit(habitId), repository.observeLogsOn(today), monthLogs) { habit, todayLogs, (m, logs) ->
            if (habit == null) return@combine HabitDetailState.Gone
            val todayLog = todayLogs.firstOrNull { it.habitId == habitId }
            val range = monthRange(habit, today)
            HabitDetailState.Loaded(
                habit = habit,
                today = today,
                stamp = stampState(habit, todayLog, today),
                checkedInAt = todayLog?.takeIf { it.status == HabitLogStatus.DONE }?.loggedAt,
                month = m,
                weeks = monthGrid(habit, logs, m, today, weekStart),
                canGoBack = m > range.start,
                canGoForward = m < range.endInclusive,
            )
        }
            .catch { emit(HabitDetailState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitDetailState.Loading)

    private val _errors = Channel<HabitError?>(Channel.BUFFERED)

    /** A failed check-in, undo or delete, for the snackbar. */
    val errors: Flow<HabitError?> = _errors.receiveAsFlow()

    fun previousMonth() = month.update { it.minusMonths(1) }

    fun nextMonth() = month.update { it.plusMonths(1) }

    fun checkIn() = run { repository.checkIn(habitId, today) }

    fun undoCheckIn() = run { repository.undoCheckIn(habitId, today) }

    /** The habit Flow then emits null and the screen closes (state [HabitDetailState.Gone]). */
    fun delete() = run { repository.delete(habitId) }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: HabitRuleException) {
                _errors.send(e.errors.firstOrNull())
            }
        }
    }
}
