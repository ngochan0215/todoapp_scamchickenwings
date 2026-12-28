package com.scamchickenwings.todoapp.ui.todo.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.data.repository.ReminderRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.navigation.TodoDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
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

sealed interface TodoDetailState {
    data object Loading : TodoDetailState
    data object Failed : TodoDetailState

    /** The todo no longer exists: it was just deleted, or the link was stale. The screen closes. */
    data object Gone : TodoDetailState

    /** [doneAt] is the local time it was done; [overdue] follows the minute ticker (B12). */
    data class Loaded(
        val todo: Todo,
        val today: LocalDate,
        val overdue: Boolean,
        val doneAt: LocalDateTime?,
        /** D02: null when there is none or it is off. */
        val remindAt: LocalDateTime?,
        /** B15 */
        val category: Category?,
    ) : TodoDetailState
}

/** What the snackbar says. */
sealed interface TodoDetailEvent {
    /** B13: the todo repeats, and its next one is due on [due]. */
    data class NextAdded(val due: LocalDate) : TodoDetailEvent
    data object Failed : TodoDetailEvent
}

/** S10 (B03): one todo, marking it done or not done (B06) and deleting it (B05). */
@HiltViewModel
class TodoDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TodoRepository,
    reminders: ReminderRepository,
    categories: CategoryRepository,
    private val clock: Clock,
    ticker: TodayTicker,
) : ViewModel() {
    private val todoId = savedStateHandle.toRoute<TodoDetailRoute>().todoId

    private val loader = DataLoader()

    val state: StateFlow<TodoDetailState> =
        loader.load<TodoDetailState>(TodoDetailState.Loading, TodoDetailState.Failed) {
            combine(
                ticker.observeNow(),
                repository.observeTodo(todoId),
                reminders.observeForTodo(todoId),
                categories.observeCategories(),
            ) { now, todo, reminder, categoryList ->
                if (todo == null) return@combine TodoDetailState.Gone
                TodoDetailState.Loaded(
                    todo = todo,
                    today = now.toLocalDate(),
                    overdue = todo.isOverdue(now.toLocalDate(), now.toLocalTime()),
                    doneAt = todo.doneAt?.let { Instant.ofEpochMilli(it).atZone(clock.zone).toLocalDateTime() },
                    remindAt = reminder?.takeIf { it.enabled }?.at,
                    category = categoryList.firstOrNull { it.id == todo.categoryId },
                )
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoDetailState.Loading)

    fun retry() = loader.retry()

    private val _events = Channel<TodoDetailEvent>(Channel.BUFFERED)
    val events: Flow<TodoDetailEvent> = _events.receiveAsFlow()

    fun setDone(done: Boolean) = run {
        val next = repository.setDone(todoId, done)
        if (next != null) _events.send(TodoDetailEvent.NextAdded(next))
    }

    /** The todo Flow then emits null and the screen closes ([TodoDetailState.Gone]). */
    fun delete() = run { repository.delete(todoId) }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                if (!dataCall(failed = false) { block(); true }) _events.send(TodoDetailEvent.Failed)
            } catch (e: TodoRuleException) {
                _events.send(TodoDetailEvent.Failed)
            }
        }
    }
}
