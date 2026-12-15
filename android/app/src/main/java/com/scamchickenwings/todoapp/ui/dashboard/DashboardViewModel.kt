package com.scamchickenwings.todoapp.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.ui.habit.weekOf
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DashboardState {
    data object Loading : DashboardState
    data object Failed : DashboardState
    data class Loaded(
        val habits: List<TodayHabit>,
        val week: List<WeekFrameDay>,
        val progress: DayProgress,
    ) : DashboardState
}

sealed interface DashboardEvent {
    data class CheckedIn(val habitId: Long, val name: String) : DashboardEvent
    data object Undone : DashboardEvent
    data class Failed(val error: HabitError?) : DashboardEvent
}

/** S02, habits half (C02, C04): today's habit stickers and the week strip. Todos come with step 5. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
@Inject
constructor(
    private val repository: HabitRepository,
    todayProvider: TodayProvider,
) : ViewModel() {
    // Read once: the screen does not roll over at midnight until F11 adds a "today" Flow.
    val today: LocalDate = todayProvider.today()

    // Settings.weekStartDay has no repository yet (F03), so the default Monday is used.
    private val week = weekOf(today, Settings().weekStartDay)

    /** Bumped by "Try again" to subscribe to the database afresh. */
    private val attempts = MutableStateFlow(0)

    val state: StateFlow<DashboardState> =
        attempts
            .flatMapLatest { attempt ->
                combine(repository.observeHabits(), repository.observeLogsBetween(week.first(), week.last())) { habits, logs ->
                    val tiles = todayHabits(habits, logs, today)
                    DashboardState.Loaded(tiles, weekFrames(habits, logs, week, today), progressOf(tiles)) as DashboardState
                }
                    .onStart { if (attempt > 0) emit(DashboardState.Loading) } // a retry shows the skeleton again
                    .catch { emit(DashboardState.Failed) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState.Loading)

    private val _events = Channel<DashboardEvent>(Channel.BUFFERED)
    val events: Flow<DashboardEvent> = _events.receiveAsFlow()

    fun retry() {
        attempts.value++
    }

    /** "Tap to stick" on a due tile (A07); tapping a done tile takes it back (A08), as on S03. */
    fun toggle(item: TodayHabit) = run {
        when (item.state) {
            TileState.Due -> {
                repository.checkIn(item.habit.id, today)
                DashboardEvent.CheckedIn(item.habit.id, item.habit.name)
            }
            TileState.Done -> {
                repository.undoCheckIn(item.habit.id, today)
                DashboardEvent.Undone
            }
            TileState.Skipped -> null
        }
    }

    /** The snackbar's Undo after a check-in. */
    fun undoCheckIn(habitId: Long) = run {
        repository.undoCheckIn(habitId, today)
        null
    }

    private fun run(block: suspend () -> DashboardEvent?) {
        viewModelScope.launch {
            val event = try {
                block()
            } catch (e: HabitRuleException) {
                DashboardEvent.Failed(e.errors.firstOrNull())
            }
            if (event != null) _events.send(event)
        }
    }
}
