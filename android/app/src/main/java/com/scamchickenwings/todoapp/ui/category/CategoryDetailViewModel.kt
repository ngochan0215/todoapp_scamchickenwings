package com.scamchickenwings.todoapp.ui.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataWrite
import com.scamchickenwings.todoapp.ui.navigation.CategoryDetailRoute
import com.scamchickenwings.todoapp.ui.todo.list.TodoListEvent
import com.scamchickenwings.todoapp.ui.todo.list.TodoListItem
import com.scamchickenwings.todoapp.ui.todo.list.TodoSection
import com.scamchickenwings.todoapp.ui.todo.list.TodoSections
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CategoryDetailState {
    data object Loading : CategoryDetailState
    data object Failed : CategoryDetailState

    /** Deleted: the screen closes. */
    data object Gone : CategoryDetailState

    data class Loaded(val category: Category, val today: LocalDate, val sections: List<TodoSection>) : CategoryDetailState
}

/** One category (B15): its progress and its todos, which can be marked done as on S04. */
@HiltViewModel
class CategoryDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val categories: CategoryRepository,
    private val todos: TodoRepository,
    private val clock: Clock,
    ticker: TodayTicker,
) : ViewModel() {
    val categoryId = savedStateHandle.toRoute<CategoryDetailRoute>().categoryId

    private val loader = DataLoader()

    val state: StateFlow<CategoryDetailState> =
        loader.load<CategoryDetailState>(CategoryDetailState.Loading, CategoryDetailState.Failed) {
            combine(
                categories.observeCategory(categoryId),
                todos.observeInCategory(categoryId),
                ticker.observeNow(),
            ) { category, list, now ->
                if (category == null) CategoryDetailState.Gone
                else CategoryDetailState.Loaded(category, now.toLocalDate(), TodoSections.category(list, now, clock.zone))
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryDetailState.Loading)

    private val _events = Channel<TodoListEvent>(Channel.BUFFERED)
    val events: Flow<TodoListEvent> = _events.receiveAsFlow()

    fun retry() = loader.retry()

    fun toggleDone(item: TodoListItem) = run {
        val done = item.status != TodoStatus.DONE
        val next = todos.setDone(item.todo.id, done)
        if (done) TodoListEvent.Done(item.todo.id, item.todo.title, next) else TodoListEvent.Reopened
    }

    fun undoDone(todoId: Long) = run {
        todos.setDone(todoId, false)
        null
    }

    /** B14: the todos stay. The state then turns to [CategoryDetailState.Gone]. */
    fun delete() = run {
        categories.delete(categoryId)
        null
    }

    private fun run(block: suspend () -> TodoListEvent?) {
        viewModelScope.launch {
            val event = try {
                dataWrite(failed = TodoListEvent.Failed, block)
            } catch (e: TodoRuleException) {
                // NOT_FOUND: deleted elsewhere in the meantime
                TodoListEvent.Failed
            }
            if (event != null) _events.send(event)
        }
    }
}
