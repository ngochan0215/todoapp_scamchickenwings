package com.scamchickenwings.todoapp.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.data.repository.HabitBreakRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.domain.stats.StreakHighlight
import com.scamchickenwings.todoapp.domain.stats.historiesOf
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.habit.weekOf
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoSections
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DashboardState {
    data object Loading : DashboardState
    data object Failed : DashboardState
    /** [progress] counts habits, [todoProgress] todos; [todos] are today's (C03), overdue first. */
    data class Loaded(
        val habits: List<TodayHabit>,
        val week: List<WeekFrameDay>,
        val progress: DayProgress,
        val todos: List<TodoListItem> = emptyList(),
        val todoProgress: DayProgress = DayProgress(done = 0, left = 0),
        val overdue: Int = 0,
        /** C07: null while no streak is long enough to show. */
        val streak: StreakHighlight? = null,
    ) : DashboardState {
        /** Nothing due today and nothing done: the clear page. */
        val isEmpty: Boolean get() = habits.isEmpty() && todos.isEmpty()

        /** Everything due today is done, and something was (C05). */
        val allDone: Boolean
            get() = progress.left + todoProgress.left == 0 && progress.done + todoProgress.done > 0
    }
}

sealed interface DashboardEvent {
    data class CheckedIn(val habitId: Long, val name: String) : DashboardEvent
    data class Skipped(val habitId: Long, val name: String) : DashboardEvent
    data object Undone : DashboardEvent
    data class Failed(val error: HabitError?) : DashboardEvent
    data class TodoDone(val todoId: Long, val title: String, val next: LocalDate?) : DashboardEvent
    data object TodoReopened : DashboardEvent
    data object TodoFailed : DashboardEvent
    /** G01: [moved] maps each moved todo to its old due date; Undo needs it and [previousTorn]. */
    data class TornOff(val day: LocalDate, val moved: Map<Long, LocalDate>, val previousTorn: LocalDate?) : DashboardEvent
}

/** G01: where the evening tear-off stands for today. */
enum class TearOff {
    /** Before [TEAR_OFF_FROM]: the sticker is plain. */
    NOT_YET,
    /** The corner is peeled and the sticker opens "Wrap up today". */
    READY,
    /** Torn off today: the status line says so until midnight. */
    WRAPPED,
    ;

    companion object {
        /** [torn] is the last day torn off; a day torn off and undone counts as not torn. */
        fun of(now: LocalDateTime, torn: LocalDate?): TearOff = when {
            torn == now.toLocalDate() -> WRAPPED
            now.hour >= TEAR_OFF_FROM -> READY
            else -> NOT_YET
        }
    }
}

/** The tear-off is offered from 18:00, when the greeting turns to evening. */
const val TEAR_OFF_FROM = 18

/**
 * S02 Today: the habit stickers and week strip (C02, C04), then today's todos (C03), with how many of
 * each are done and left (C05).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
@Inject
constructor(
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    private val todos: TodoRepository,
    breaks: HabitBreakRepository,
    focus: FocusRepository,
    private val clock: Clock,
    todayProvider: TodayProvider,
    ticker: TodayTicker,
) : ViewModel() {
    /** Moves on at midnight and after a clock change, so the page turns while the screen is open (F11). */
    val today: StateFlow<LocalDate> =
        ticker.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), todayProvider.today())

    // The minute ticker moves a todo due at 14:00 to overdue at 14:00, as on S04.
    private val now: Flow<LocalDateTime> =
        ticker.observeNow().shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** C01: follows the minute ticker, so the greeting changes at 12:00 and 18:00 on an open screen. */
    val dayPart: StateFlow<DayPart> =
        now.map { DayPart.of(it.hour) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayPart.of(todayProvider.now().hour))

    /** G01: follows the minute ticker and the saved tear-off day, so the corner peels at 18:00. */
    val tearOff: StateFlow<TearOff> =
        combine(now, settings.lastTornDate, TearOff::of)
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TearOff.NOT_YET)

    private val loader = DataLoader()

    /** G03: today's break. Extra to the page, so it is left out when it cannot be read. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val habitBreak: StateFlow<HabitBreak?> =
        today.flatMapLatest { day -> breaks.observeOpen(day).map { rest -> rest?.takeIf { day in it } } }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** G04: the timer that is on. */
    val focus: StateFlow<FocusSession?> =
        focus.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state: StateFlow<DashboardState> =
        loader.load<DashboardState>(DashboardState.Loading, DashboardState.Failed) {
            combine(today, settings.weekStartDay, ::Pair)
                .flatMapLatest { (day, weekStart) -> dayState(day, weekStart) }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState.Loading)

    private fun dayState(day: LocalDate, weekStart: DayOfWeek): Flow<DashboardState> {
        val week = weekOf(day, weekStart)
        return combine(
            repository.observeHabits(),
            // Every log up to today, not only the week: a streak looks back to the start date (C07).
            repository.observeLogsUpTo(day),
            repository.observeSchedules(),
            todos.observeOpenAndDoneOn(day),
            now,
        ) { habits, logs, schedules, todoList, at ->
            val tiles = todayHabits(habits, logs, day)
            val items = TodoSections.today(todoList, at, clock.zone)
            DashboardState.Loaded(
                habits = tiles,
                week = weekFrames(habits, logs, week, day, ScheduleResolver.byHabit(schedules)),
                progress = progressOf(tiles),
                todos = items,
                todoProgress = DayProgress(
                    done = items.count { it.status == TodoStatus.DONE },
                    left = items.count { it.status != TodoStatus.DONE },
                ),
                overdue = items.count { it.status == TodoStatus.OVERDUE },
                streak = StreakHighlight.of(historiesOf(habits, schedules, logs), day),
            )
        }
    }

    private val _events = Channel<DashboardEvent>(Channel.BUFFERED)
    val events: Flow<DashboardEvent> = _events.receiveAsFlow()

    fun retry() = loader.retry()

    /**
     * "Tap to stick" on a due tile (A07), or one more on a partial one (A16); tapping a done tile takes
     * one back (A08), as on S03.
     */
    fun toggle(item: TodayHabit) = run {
        when (item.state) {
            TileState.Due, TileState.Partial -> {
                repository.checkIn(item.habit.id, today.value)
                DashboardEvent.CheckedIn(item.habit.id, item.habit.name)
            }
            TileState.Done -> {
                repository.undoCheckIn(item.habit.id, today.value)
                DashboardEvent.Undone
            }
            TileState.Skipped -> null
        }
    }

    /** P04: check in with a note (A14). */
    fun checkIn(item: TodayHabit, note: String) = run {
        repository.checkIn(item.habit.id, today.value, note)
        DashboardEvent.CheckedIn(item.habit.id, item.habit.name)
    }

    /** P04: skip today (A13), with an optional note. */
    fun skip(item: TodayHabit, note: String) = run {
        repository.skip(item.habit.id, today.value, note)
        DashboardEvent.Skipped(item.habit.id, item.habit.name)
    }

    /** The snackbar's Undo after a check-in or a skip. */
    fun undoCheckIn(habitId: Long) = run {
        repository.undoCheckIn(habitId, today.value)
        null
    }

    /** The todo's box: done or not done (B06), as on S04. */
    fun toggleTodo(item: TodoListItem) = run {
        val done = item.status != TodoStatus.DONE
        val next = todos.setDone(item.todo.id, done)
        if (done) DashboardEvent.TodoDone(item.todo.id, item.todo.title, next) else DashboardEvent.TodoReopened
    }

    /** The snackbar's Undo after marking a todo done (P11). */
    fun undoTodo(todoId: Long) = run {
        todos.setDone(todoId, false)
        null
    }

    /** G01: tear off today, moving the todos in [moveIds] to tomorrow first (none for "Just tear off"). */
    fun tearOff(moveIds: List<Long>) = run {
        val day = today.value
        val previous = settings.lastTornDate.first()
        val moved = if (moveIds.isEmpty()) emptyMap() else todos.moveToNextDay(moveIds, day)
        settings.setLastTornDate(day)
        DashboardEvent.TornOff(day, moved, previous)
    }

    /** The snackbar's Undo after a tear-off: the todos go back and the corner peels again. */
    fun undoTearOff(event: DashboardEvent.TornOff) = run {
        if (event.moved.isNotEmpty()) todos.restoreDueDates(event.moved, movedTo = event.day.plusDays(1))
        settings.setLastTornDate(event.previousTorn)
        null
    }

    private fun run(block: suspend () -> DashboardEvent?) {
        viewModelScope.launch {
            val event = try {
                dataCall(failed = DashboardEvent.Failed(null), block)
            } catch (e: HabitRuleException) {
                DashboardEvent.Failed(e.errors.firstOrNull())
            } catch (e: TodoRuleException) {
                // NOT_FOUND: deleted elsewhere in the meantime
                DashboardEvent.TodoFailed
            }
            if (event != null) _events.send(event)
        }
    }
}
