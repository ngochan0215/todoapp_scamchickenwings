package com.scamchickenwings.todoapp.ui.habit.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.habit.weekMarks
import com.scamchickenwings.todoapp.ui.habit.weekOf
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitListItem(val habit: Habit, val stamp: StampState, val week: List<WeekDay>)

sealed interface HabitListState {
    data object Loading : HabitListState
    data object Failed : HabitListState
    data class Loaded(val today: LocalDate, val items: List<HabitListItem>) : HabitListState
}

sealed interface HabitListEvent {
    data class CheckedIn(val habitId: Long, val name: String) : HabitListEvent
    data object Undone : HabitListEvent
    data class Failed(val error: HabitError?) : HabitListEvent
}

/** S03: the habits in display order, each with today's stamp and this week's marks. */
@HiltViewModel
class HabitListViewModel
@Inject
constructor(
    private val repository: HabitRepository,
    todayProvider: TodayProvider,
) : ViewModel() {
    // Read once: the list does not roll over at midnight until F11 adds a "today" Flow.
    private val today = todayProvider.today()

    // Settings.weekStartDay has no repository yet (F03), so the default Monday is used.
    private val week = weekOf(today, Settings().weekStartDay)

    val state: StateFlow<HabitListState> =
        combine(repository.observeHabits(), repository.observeLogsBetween(week.first(), week.last())) { habits, logs ->
            val items = habits.map { habit ->
                val todayLog = logs.firstOrNull { it.habitId == habit.id && it.date == today }
                HabitListItem(habit, stampState(habit, todayLog, today), weekMarks(habit, logs, week, today))
            }
            HabitListState.Loaded(today, items) as HabitListState
        }
            .catch { emit(HabitListState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitListState.Loading)

    private val _events = Channel<HabitListEvent>(Channel.BUFFERED)
    val events: Flow<HabitListEvent> = _events.receiveAsFlow()

    /** A07 on a due stamp, A08 on a done one ("tap the button again"). */
    fun toggleStamp(item: HabitListItem) = run {
        when (item.stamp) {
            StampState.Due -> {
                repository.checkIn(item.habit.id, today)
                HabitListEvent.CheckedIn(item.habit.id, item.habit.name)
            }
            StampState.Done -> {
                repository.undoCheckIn(item.habit.id, today)
                HabitListEvent.Undone
            }
            else -> null
        }
    }

    /** The snackbar's Undo after a check-in. */
    fun undoCheckIn(habitId: Long) = run {
        repository.undoCheckIn(habitId, today)
        null
    }

    private fun run(block: suspend () -> HabitListEvent?) {
        viewModelScope.launch {
            val event = try {
                block()
            } catch (e: HabitRuleException) {
                HabitListEvent.Failed(e.errors.firstOrNull())
            }
            if (event != null) _events.send(event)
        }
    }
}
