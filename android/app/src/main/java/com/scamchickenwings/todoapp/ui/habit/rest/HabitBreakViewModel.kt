package com.scamchickenwings.todoapp.ui.habit.rest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitBreakRepository
import com.scamchickenwings.todoapp.domain.model.BreakError
import com.scamchickenwings.todoapp.domain.model.BreakRuleException
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.TetHoliday
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HabitBreakState {
    data object Loading : HabitBreakState
    data object Failed : HabitBreakState

    data class Loaded(
        val today: LocalDate,
        /** The break under way or ahead; null when none is planned. */
        val saved: HabitBreak?,
        /** What the two date fields show. */
        val form: HabitBreak,
        /** Offered while nothing is planned and Tết is near. */
        val tet: HabitBreak?,
    ) : HabitBreakState {
        val underWay: Boolean get() = saved != null && today in saved
        val canSave: Boolean get() = form != saved

        /** An unchanged break has nothing to correct. */
        val errors: Set<BreakError> get() = if (canSave) form.validate(today, saved) else emptySet()
    }
}

enum class HabitBreakEvent { SAVED, ENDED, CALLED_OFF, FAILED }

/** G03: days off for every habit. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitBreakViewModel @Inject constructor(
    private val repository: HabitBreakRepository,
    ticker: TodayTicker,
) : ViewModel() {
    private val loader = DataLoader()

    /** The dates picked but not saved yet. */
    private val edited = MutableStateFlow<HabitBreak?>(null)

    val state: StateFlow<HabitBreakState> =
        loader.load<HabitBreakState>(HabitBreakState.Loading, HabitBreakState.Failed) {
            ticker.observe().flatMapLatest { today ->
                combine(repository.observeOpen(today), edited) { saved, edit ->
                    HabitBreakState.Loaded(
                        today = today,
                        saved = saved,
                        form = edit ?: saved ?: HabitBreak(today, today),
                        tet = TetHoliday.next(today).takeIf {
                            saved == null && it != edit && ChronoUnit.DAYS.between(today, it.start) <= TET_NEAR_DAYS
                        },
                    )
                }
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitBreakState.Loading)

    private val _events = Channel<HabitBreakEvent>(Channel.BUFFERED)
    val events: Flow<HabitBreakEvent> = _events.receiveAsFlow()

    fun retry() = loader.retry()

    /** A first day after the last one takes the last day with it. */
    fun setStart(date: LocalDate) = edit { HabitBreak(date, maxOf(date, it.end)) }

    fun setEnd(date: LocalDate) = edit { it.copy(end = date) }

    fun use(rest: HabitBreak) = edit { rest }

    private fun edit(change: (HabitBreak) -> HabitBreak) {
        val loaded = state.value as? HabitBreakState.Loaded ?: return
        edited.value = change(loaded.form)
    }

    fun save() {
        val loaded = state.value as? HabitBreakState.Loaded ?: return
        if (!loaded.canSave || loaded.errors.isNotEmpty()) return
        run {
            repository.save(loaded.form)
            HabitBreakEvent.SAVED
        }
    }

    /** Ends the break under way, or calls off the one ahead. */
    fun end() {
        val loaded = state.value as? HabitBreakState.Loaded ?: return
        run {
            repository.end()
            if (loaded.underWay) HabitBreakEvent.ENDED else HabitBreakEvent.CALLED_OFF
        }
    }

    private fun run(block: suspend () -> HabitBreakEvent) {
        viewModelScope.launch {
            val event = try {
                dataCall(HabitBreakEvent.FAILED, block)
            } catch (_: BreakRuleException) {
                // Midnight passed in the moment between; the fields show it with the new date.
                HabitBreakEvent.FAILED
            }
            if (event != HabitBreakEvent.FAILED) edited.value = null
            _events.send(event)
        }
    }

    private companion object {
        /** Early enough to plan the holiday, late enough not to be in the way all year. */
        const val TET_NEAR_DAYS = 60
    }
}
