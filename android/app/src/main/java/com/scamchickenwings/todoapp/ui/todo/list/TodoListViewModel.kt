package com.scamchickenwings.todoapp.ui.todo.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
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

sealed interface TodoListState {
    data object Loading : TodoListState
    data object Failed : TodoListState
    data class Loaded(val today: LocalDate, val sections: List<TodoSection>) : TodoListState
}

sealed interface TodoListEvent {
    data class Done(val todoId: Long, val title: String) : TodoListEvent
    data object Reopened : TodoListEvent
    data object Failed : TodoListEvent
}

/** S04 (B02): every todo grouped by date; the box marks it done or not done (B06). */
@HiltViewModel
class TodoListViewModel
@Inject
constructor(
    private val repository: TodoRepository,
    private val clock: Clock,
    ticker: TodayTicker,
) : ViewModel() {
    val state: StateFlow<TodoListState> =
        // The minute ticker moves a todo due at 14:00 into Overdue at 14:00, and today on at midnight.
        combine(ticker.observeNow(), repository.observeTodos()) { now, todos ->
            TodoListState.Loaded(now.toLocalDate(), TodoSections.group(todos, now, clock.zone)) as TodoListState
        }
            .catch { emit(TodoListState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoListState.Loading)

    private val _events = Channel<TodoListEvent>(Channel.BUFFERED)
    val events: Flow<TodoListEvent> = _events.receiveAsFlow()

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
