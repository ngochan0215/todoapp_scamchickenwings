package com.scamchickenwings.todoapp.ui.stats.report

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.stats.WeeklyReport
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

sealed interface ReportState {
    data object Loading : ReportState
    data object Failed : ReportState
    data class Loaded(
        val today: LocalDate,
        val lastWeek: Boolean,
        val report: WeeklyReport,
        /** E04 */
        val todosDone: Int,
    ) : ReportState {
        /** No habits and no todo done that week: nothing to draw. */
        val isEmpty: Boolean get() = report.habits.isEmpty() && todosDone == 0
    }
}

/** S05: the weekly report (E01 to E07) for this week or the one before (E06). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportViewModel
@Inject
constructor(
    private val savedState: SavedStateHandle,
    habits: HabitRepository,
    todos: TodoRepository,
    settings: SettingsRepository,
    ticker: TodayTicker,
) : ViewModel() {
    private val lastWeek = savedState.getStateFlow(KEY_LAST_WEEK, false)

    val state: StateFlow<ReportState> =
        combine(ticker.observe(), settings.weekStartDay, lastWeek) { today, weekStart, last ->
            Triple(today, WeeklyStats.weekOf(if (last) today.minusWeeks(1) else today, weekStart), last)
        }
            .flatMapLatest { (today, week, last) ->
                combine(
                    habits.observeHabits(),
                    habits.observeSchedules(),
                    // Every log up to today: the best streak looks back to the start date.
                    habits.observeLogsUpTo(today),
                    todos.observeDoneCount(week.start, week.end.plusDays(1)),
                ) { active, schedules, logs, done ->
                    ReportState.Loaded(today, last, WeeklyReport.of(active, schedules, logs, week, today), done)
                }
            }
            .catch<ReportState> { emit(ReportState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportState.Loading)

    fun showLastWeek(value: Boolean) {
        savedState[KEY_LAST_WEEK] = value
    }

    private companion object {
        const val KEY_LAST_WEEK = "last_week"
    }
}
