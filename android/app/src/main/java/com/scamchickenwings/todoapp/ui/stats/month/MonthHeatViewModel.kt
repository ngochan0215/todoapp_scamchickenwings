package com.scamchickenwings.todoapp.ui.stats.month

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.stats.Completion
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import com.scamchickenwings.todoapp.domain.stats.historiesOf
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

sealed interface MonthHeatState {
    data object Loading : MonthHeatState
    data object Failed : MonthHeatState

    /** No habits, so no days to colour. */
    data object Empty : MonthHeatState
    data class Loaded(
        val today: LocalDate,
        val month: YearMonth,
        val weeks: List<List<HeatDay?>>,
        /** The whole month up to today. */
        val total: Completion,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        /** Null when the shown month has no chosen day. */
        val selected: HeatDay?,
        val selectedHabits: List<HeatHabit>,
    ) : MonthHeatState
}

/** S12 (E08): a month of days, each filled by how much of it was done, and one day's habits. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MonthHeatViewModel
@Inject
constructor(
    habits: HabitRepository,
    settings: SettingsRepository,
    ticker: TodayTicker,
) : ViewModel() {
    /** Months back (negative) from the current one, and the day tapped; null means today. */
    private data class Choice(val offset: Long = 0, val day: LocalDate? = null)

    private val choice = MutableStateFlow(Choice())

    val state: StateFlow<MonthHeatState> =
        ticker.observe()
            .flatMapLatest { today ->
                val histories = combine(
                    habits.observeHabits(),
                    habits.observeSchedules(),
                    habits.observeLogsUpTo(today),
                    ::historiesOf,
                )
                combine(histories, settings.weekStartDay, choice) { byHabit, weekStart, chosen ->
                    if (byHabit.isEmpty()) return@combine MonthHeatState.Empty
                    val current = YearMonth.from(today)
                    val month = current.plusMonths(chosen.offset)
                    val weeks = heatWeeks(byHabit.values, month, weekStart, today)
                    val days = weeks.flatten().filterNotNull()
                    val selected = days.firstOrNull { it.date == (chosen.day ?: today) }
                    MonthHeatState.Loaded(
                        today = today,
                        month = month,
                        weeks = weeks,
                        total = WeeklyStats.rate(byHabit.values.toList(), days.map { it.date }, today),
                        canGoBack = month > firstMonth(byHabit.keys, today),
                        canGoForward = month < current,
                        selected = selected,
                        selectedHabits = selected?.let { heatHabits(byHabit, it.date) }.orEmpty(),
                    )
                }
            }
            .catch { emit(MonthHeatState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthHeatState.Loading)

    fun previousMonth() = choice.update { it.copy(offset = it.offset - 1) }

    fun nextMonth() = choice.update { it.copy(offset = it.offset + 1) }

    fun select(day: LocalDate) = choice.update { it.copy(day = day) }
}
