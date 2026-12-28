package com.scamchickenwings.todoapp.ui.habit.archived

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ArchivedState {
    data object Loading : ArchivedState
    data object Failed : ArchivedState
    data class Loaded(val habits: List<Habit>) : ArchivedState
}

sealed interface ArchivedEvent {
    data class Restored(val name: String) : ArchivedEvent
    data object Failed : ArchivedEvent
}

/** S09 (A12): archived habits, most recent first, to restore or delete. */
@HiltViewModel
class ArchivedHabitsViewModel @Inject constructor(private val repository: HabitRepository) : ViewModel() {
    private val loader = DataLoader()

    val state: StateFlow<ArchivedState> =
        loader.load<ArchivedState>(ArchivedState.Loading, ArchivedState.Failed) {
            repository.observeArchived()
                .map<List<Habit>, ArchivedState> { ArchivedState.Loaded(it) }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArchivedState.Loading)

    fun retry() = loader.retry()

    private val _events = Channel<ArchivedEvent>(Channel.BUFFERED)
    val events: Flow<ArchivedEvent> = _events.receiveAsFlow()

    fun restore(habit: Habit) = run {
        repository.restore(habit.id)
        ArchivedEvent.Restored(habit.name)
    }

    /** After P01: logs, schedules and the reminder go with it. */
    fun delete(habit: Habit) = run {
        repository.delete(habit.id)
        null
    }

    private fun run(block: suspend () -> ArchivedEvent?) {
        viewModelScope.launch {
            val event = try {
                dataCall(failed = ArchivedEvent.Failed, block)
            } catch (e: HabitRuleException) {
                ArchivedEvent.Failed
            }
            if (event != null) _events.send(event)
        }
    }
}
