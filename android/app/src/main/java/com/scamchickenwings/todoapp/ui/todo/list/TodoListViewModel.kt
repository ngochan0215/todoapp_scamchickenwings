package com.scamchickenwings.todoapp.ui.todo.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.habit.monthWeeks
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The chips above the list (B10). */
enum class TodoFilter { All, Today, Overdue, Done }

sealed interface TodoListState {
    data object Loading : TodoListState
    data object Failed : TodoListState

    /**
     * [jumpedTo] is the day picked with "Jump to a day" (Done filter only). The Done history starts
     * at [loadedFrom]; [canLoadEarlier]: there are done todos before it.
     */
    data class Loaded(
        val today: LocalDate,
        val filter: TodoFilter,
        val sections: List<TodoSection>,
        val jumpedTo: LocalDate? = null,
        val loadedFrom: LocalDate? = null,
        val canLoadEarlier: Boolean = false,
    ) : TodoListState
}

/** One day of the "Jump to a day" calendar; [hasDone]: a todo was done that day. */
data class PickDay(val date: LocalDate, val hasDone: Boolean)

data class DayPickerState(
    val today: LocalDate,
    val month: YearMonth,
    val weeks: List<List<PickDay?>>,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
)

sealed interface TodoListEvent {
    data class Done(val todoId: Long, val title: String) : TodoListEvent
    data object Reopened : TodoListEvent
    data object Failed : TodoListEvent
}

/**
 * S04 (B02, B10): the todo list by filter. All shows open todos and those done today by date; Done is
 * the history of done todos by the day they were done, loaded a month at a time, with a calendar to
 * jump to one day. The box marks a todo done or not done (B06).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodoListViewModel
@Inject
constructor(
    private val repository: TodoRepository,
    settings: SettingsRepository,
    private val clock: Clock,
    ticker: TodayTicker,
) : ViewModel() {
    private val filter = MutableStateFlow(TodoFilter.All)
    private val jumpedTo = MutableStateFlow<LocalDate?>(null)

    /** How many months of the Done history are loaded, this month included. */
    private val doneMonths = MutableStateFlow(1)

    /** The calendar's month while "Jump to a day" is open, else null. */
    private val pickerMonth = MutableStateFlow<YearMonth?>(null)

    // The minute ticker moves a todo due at 14:00 into Overdue at 14:00, and today on at midnight.
    private val now: Flow<LocalDateTime> =
        ticker.observeNow().shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    private val today: Flow<LocalDate> = now.map { it.toLocalDate() }.distinctUntilChanged()

    private data class Query(val filter: TodoFilter, val jumpedTo: LocalDate?, val months: Int, val today: LocalDate)

    val state: StateFlow<TodoListState> =
        combine(filter, jumpedTo, doneMonths, today, ::Query)
            .flatMapLatest { q -> load(q) }
            .catch { emit(TodoListState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoListState.Loading)

    val dayPicker: StateFlow<DayPickerState?> =
        pickerMonth
            .flatMapLatest { month ->
                if (month == null) flowOf(null)
                else combine(
                    repository.observeDoneDays(month),
                    repository.observeFirstDoneDay(),
                    settings.weekStartDay,
                    today,
                ) { doneDays, firstDone, weekStart, day ->
                    DayPickerState(
                        today = day,
                        month = month,
                        weeks = monthWeeks(month, weekStart).map { week ->
                            week.map { date -> date?.let { PickDay(it, it in doneDays) } }
                        },
                        canGoBack = month > YearMonth.from(firstDone ?: day),
                        canGoForward = month < YearMonth.from(day),
                    )
                }
            }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun load(q: Query): Flow<TodoListState> = when {
        q.filter == TodoFilter.Done && q.jumpedTo != null ->
            combine(repository.observeOnDay(q.jumpedTo), now) { todos, at ->
                TodoListState.Loaded(q.today, q.filter, TodoSections.day(todos, q.jumpedTo, at, clock.zone), q.jumpedTo)
            }

        q.filter == TodoFilter.Done -> {
            val from = YearMonth.from(q.today).minusMonths(q.months - 1L).atDay(1)
            combine(repository.observeDoneSince(from), repository.observeFirstDoneDay()) { todos, first ->
                TodoListState.Loaded(
                    q.today,
                    q.filter,
                    TodoSections.history(todos, clock.zone),
                    loadedFrom = from,
                    canLoadEarlier = first != null && first < from,
                )
            }
        }

        else ->
            combine(repository.observeOpenAndDoneOn(q.today), now) { todos, at ->
                val sections = TodoSections.group(todos, at, clock.zone)
                TodoListState.Loaded(
                    at.toLocalDate(),
                    q.filter,
                    when (q.filter) {
                        TodoFilter.Today -> sections.filter { it.key == TodoSectionKey.Day(at.toLocalDate()) }
                        TodoFilter.Overdue -> sections.filter { it.key == TodoSectionKey.Overdue }
                        else -> sections
                    },
                )
            }
    }

    private val _events = Channel<TodoListEvent>(Channel.BUFFERED)
    val events: Flow<TodoListEvent> = _events.receiveAsFlow()

    fun selectFilter(selected: TodoFilter) {
        filter.value = selected
        jumpedTo.value = null
        doneMonths.value = 1
    }

    /** The Done history reached its end: load the month before. */
    fun loadEarlier() = doneMonths.update { it + 1 }

    fun openDayPicker() {
        val loaded = state.value as? TodoListState.Loaded ?: return
        pickerMonth.value = YearMonth.from(loaded.jumpedTo ?: loaded.today)
    }

    fun previousMonth() = pickerMonth.update { it?.minusMonths(1) }

    fun nextMonth() = pickerMonth.update { it?.plusMonths(1) }

    fun closeDayPicker() {
        pickerMonth.value = null
    }

    fun jumpTo(day: LocalDate) {
        jumpedTo.value = day
        pickerMonth.value = null
    }

    /** The banner's "Back to latest": the Done history from the newest again. */
    fun backToLatest() {
        jumpedTo.value = null
    }

    /** B06: a tap on the box finishes an open todo, or reopens a done one. */
    fun toggleDone(item: TodoListItem) = run {
        val done = item.status != TodoStatus.DONE
        repository.setDone(item.todo.id, done)
        if (done) TodoListEvent.Done(item.todo.id, item.todo.title) else TodoListEvent.Reopened
    }

    /** The snackbar's Undo after marking a todo done (P11). */
    fun undoDone(todoId: Long) = run {
        repository.setDone(todoId, false)
        null
    }

    private fun run(block: suspend () -> TodoListEvent?) {
        viewModelScope.launch {
            val event = try {
                block()
            } catch (e: TodoRuleException) {
                // NOT_FOUND: deleted elsewhere in the meantime
                TodoListEvent.Failed
            }
            if (event != null) _events.send(event)
        }
    }
}
