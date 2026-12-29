package com.scamchickenwings.todoapp.ui.focus

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.FocusSession
import com.scamchickenwings.todoapp.domain.model.FocusTarget
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.navigation.FocusRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FocusState {
    data object Loading : FocusState
    data object Failed : FocusState

    /** No timer, and nothing to start one for: the habit or todo is gone, or the timer was stopped. The screen closes. */
    data object Gone : FocusState

    /** Choosing a length. [countsOne]: a finished session adds one to the habit (A16). */
    data class Setup(val target: FocusTarget, val minutes: Int, val countsOne: Boolean) : FocusState

    data class On(
        val session: FocusSession,
        /** For the clock, to the second. */
        val leftMs: Long,
        /** The habit can still be checked in today, or the todo is still open. */
        val canComplete: Boolean,
        /** Opened to focus on something else than this session is for. */
        val otherAsked: Boolean,
    ) : FocusState
}

enum class FocusEvent { CHECKED_IN, TODO_DONE, FAILED }

/** What the timer needs to know about a habit or todo. */
private data class TargetInfo(val target: FocusTarget, val countsOne: Boolean, val open: Boolean)

/** G04: the focus timer for one habit (from S07) or todo (from S10), or the timer that is on (from S02). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FocusViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: FocusRepository,
    private val habits: HabitRepository,
    private val todos: TodoRepository,
    private val ticker: TodayTicker,
    private val clock: Clock,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<FocusRoute>()
    private val minutes = MutableStateFlow(FocusSession.DEFAULT_MINUTES)
    private val loader = DataLoader()

    val state: StateFlow<FocusState> =
        loader.load<FocusState>(FocusState.Loading, FocusState.Failed) {
            val asked = when {
                route.habitId != null -> infoOf(FocusTarget.Kind.HABIT, route.habitId)
                route.todoId != null -> infoOf(FocusTarget.Kind.TODO, route.todoId)
                else -> flowOf(null)
            }
            combine(repository.session, asked, ::Pair).distinctUntilChanged().flatMapLatest { (session, info) ->
                when {
                    session != null -> on(session, info)
                    info != null -> minutes.map { FocusState.Setup(info.target, it, info.countsOne) }
                    else -> flowOf(FocusState.Gone)
                }
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusState.Loading)

    private fun on(session: FocusSession, asked: TargetInfo?): Flow<FocusState> {
        val otherAsked = asked != null && (asked.target.kind != session.target.kind || asked.target.id != session.target.id)
        return combine(leftOf(session), infoOf(session.target.kind, session.target.id)) { left, info ->
            FocusState.On(session, left, canComplete = info != null && info.open && !info.countsOne, otherAsked = otherAsked)
        }
    }

    /** Each second while it runs; at zero the session is finished here, in case the alarm comes late. */
    private fun leftOf(session: FocusSession): Flow<Long> = flow {
        while (true) {
            val left = session.leftAt(clock.millis())
            emit(left)
            if (!session.isRunning) return@flow
            if (left == 0L) break
            // To the next whole second left, so the clock never skips one.
            delay((left - 1) % 1000 + 1)
        }
        viewModelScope.launch { dataCall(Unit) { repository.refresh() } }
    }

    private fun infoOf(kind: FocusTarget.Kind, id: Long): Flow<TargetInfo?> = when (kind) {
        FocusTarget.Kind.HABIT -> ticker.observe().flatMapLatest { today -> habitInfo(id, today) }
        FocusTarget.Kind.TODO -> todos.observeTodo(id).map { todo ->
            todo?.let { TargetInfo(FocusTarget(kind, id, it.title), countsOne = false, open = !it.isDone) }
        }
    }

    private fun habitInfo(id: Long, today: LocalDate): Flow<TargetInfo?> =
        combine(habits.observeHabit(id), habits.observeLogsOn(today)) { habit: Habit?, logs ->
            habit?.let {
                val log = logs.firstOrNull { log -> log.habitId == id }
                TargetInfo(
                    target = FocusTarget(FocusTarget.Kind.HABIT, id, it.name),
                    countsOne = it.targetCount > 1,
                    // A day in a break (G03) can still be checked in.
                    open = stampState(it, log?.takeUnless { l -> l.onBreak }, today) == StampState.Due,
                )
            }
        }

    private val _events = Channel<FocusEvent>(Channel.BUFFERED)
    val events: Flow<FocusEvent> = _events.receiveAsFlow()

    fun retry() = loader.retry()

    fun setMinutes(value: Int) {
        minutes.value = value
    }

    fun start() {
        val setup = state.value as? FocusState.Setup ?: return
        run { repository.start(setup.target, setup.minutes); null }
    }

    fun pause() = run { repository.pause(); null }
    fun resume() = run { repository.resume(); null }
    fun startBreak() = run { repository.startBreak(); null }
    fun startAgain() = run { repository.startAgain(); null }

    /** Stop, or Finish when the time is up. */
    fun stop() = run { repository.clear(); null }

    /** Checks the habit in for today, or marks the todo done. */
    fun complete() {
        val target = (state.value as? FocusState.On)?.session?.target ?: return
        run {
            when (target.kind) {
                FocusTarget.Kind.HABIT -> {
                    habits.checkIn(target.id, LocalDate.now(clock))
                    FocusEvent.CHECKED_IN
                }
                FocusTarget.Kind.TODO -> {
                    todos.setDone(target.id, true)
                    FocusEvent.TODO_DONE
                }
            }
        }
    }

    private fun run(block: suspend () -> FocusEvent?) {
        viewModelScope.launch {
            val event = try {
                dataCall(FocusEvent.FAILED, block)
            } catch (_: HabitRuleException) {
                FocusEvent.FAILED
            } catch (_: TodoRuleException) {
                FocusEvent.FAILED
            }
            if (event != null) _events.send(event)
        }
    }
}
