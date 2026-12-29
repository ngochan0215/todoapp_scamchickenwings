package com.scamchickenwings.todoapp.ui.habit.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.scheduleOf
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.habit.weekMarks
import com.scamchickenwings.todoapp.ui.habit.weekOf
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [count] is today's check-ins, for a partial stamp ("5/8", A16). */
data class HabitListItem(val habit: Habit, val stamp: StampState, val week: List<WeekDay>, val count: Int = 0)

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
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitListViewModel
@Inject
constructor(
    private val repository: HabitRepository,
    settings: SettingsRepository,
    todayProvider: TodayProvider,
    ticker: TodayTicker,
) : ViewModel() {
    /** Moves on at midnight and after a clock change (F11). */
    private val today: StateFlow<LocalDate> =
        ticker.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), todayProvider.today())

    private val loader = DataLoader()

    val state: StateFlow<HabitListState> =
        loader.load<HabitListState>(HabitListState.Loading, HabitListState.Failed) {
            combine(today, settings.weekStartDay, ::Pair)
                .flatMapLatest { (day, weekStart) ->
                    val week = weekOf(day, weekStart)
                    combine(
                        repository.observeHabits(),
                        repository.observeLogsBetween(week.first(), week.last()),
                        repository.observeSchedules(),
                    ) { habits, logs, schedules ->
                        val byHabit = ScheduleResolver.byHabit(schedules)
                        val items = habits.map { habit ->
                            val todayLog = logs.firstOrNull { it.habitId == habit.id && it.date == day }
                            val marks = weekMarks(habit, logs, week, day, scheduleOf(habit, byHabit))
                            val count = todayLog?.takeIf { it.status == HabitLogStatus.DONE }?.count ?: 0
                            HabitListItem(habit, stampState(habit, todayLog, day), marks, count)
                        }
                        HabitListState.Loaded(day, items) as HabitListState
                    }
                }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitListState.Loading)

    fun retry() = loader.retry()

    private val _events = Channel<HabitListEvent>(Channel.BUFFERED)
    val events: Flow<HabitListEvent> = _events.receiveAsFlow()

    /** A07 on a due stamp, one more on a partial one (A16), A08 on a done one ("tap the button again"). */
    fun toggleStamp(item: HabitListItem) = run {
        when (item.stamp) {
            StampState.Due, StampState.Partial -> {
                repository.checkIn(item.habit.id, today.value)
                HabitListEvent.CheckedIn(item.habit.id, item.habit.name)
            }
            StampState.Done -> {
                repository.undoCheckIn(item.habit.id, today.value)
                HabitListEvent.Undone
            }
            else -> null
        }
    }

    /** A15: the habits in their new order, after a drag or Move up / Move down. */
    fun reorder(ids: List<Long>) = run {
        repository.reorder(ids)
        null
    }

    /** The snackbar's Undo after a check-in. */
    fun undoCheckIn(habitId: Long) = run {
        repository.undoCheckIn(habitId, today.value)
        null
    }

    private fun run(block: suspend () -> HabitListEvent?) {
        viewModelScope.launch {
            val event = try {
                dataCall(failed = HabitListEvent.Failed(null), block)
            } catch (e: HabitRuleException) {
                HabitListEvent.Failed(e.errors.firstOrNull())
            }
            if (event != null) _events.send(event)
        }
    }
}
