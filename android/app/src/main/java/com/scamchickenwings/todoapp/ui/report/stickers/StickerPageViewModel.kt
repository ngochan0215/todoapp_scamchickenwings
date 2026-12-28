package com.scamchickenwings.todoapp.ui.report.stickers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.ui.DataLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

sealed interface StickerPageState {
    data object Loading : StickerPageState
    data object Failed : StickerPageState

    /** No habit was ever added, so there is nothing to collect yet. */
    data object Empty : StickerPageState

    data class Loaded(
        /** Habits to filter by: the active ones. */
        val habits: List<Habit>,
        /** The habit shown alone, or null for all of them. */
        val filter: Long?,
        val today: LocalDate,
        val month: YearMonth,
        val weeks: List<List<StickerDay?>>,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        /** The day under the calendar; null when none of this month is picked. */
        val selected: StickerDay?,
    ) : StickerPageState {
        val total: Int get() = weeks.sumOf { week -> week.sumOf { it?.done ?: 0 } }
    }
}

/** S12: the month as a sticker page (G09), which is also the monthly heatmap (E08). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StickerPageViewModel
@Inject
constructor(
    repository: HabitRepository,
    settings: SettingsRepository,
    todayProvider: TodayProvider,
    ticker: TodayTicker,
) : ViewModel() {
    /** Months back (negative) from the current one, so a new month moves the page with it. */
    private val monthOffset = MutableStateFlow(0L)
    private val filter = MutableStateFlow<Long?>(null)

    /** Null until a day is tapped: the page then shows today. */
    private val picked = MutableStateFlow<LocalDate?>(null)

    private val today: StateFlow<LocalDate> =
        ticker.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), todayProvider.today())

    private val loader = DataLoader()

    val state: StateFlow<StickerPageState> =
        loader.load<StickerPageState>(StickerPageState.Loading, StickerPageState.Failed) {
            combine(today, monthOffset) { day, offset -> day to YearMonth.from(day).plusMonths(offset) }
                .flatMapLatest { (day, month) ->
                    val habits = combine(repository.observeHabits(), repository.observeArchived()) { active, archived -> active + archived }
                    val choices = combine(filter, picked, settings.weekStartDay, ::Triple)
                    combine(
                        habits,
                        repository.observeLogsBetween(month.atDay(1), month.atEndOfMonth()),
                        repository.observeSchedules(),
                        choices,
                    ) { all, logs, schedules, (filterId, pickedDay, weekStart) ->
                        if (all.isEmpty()) return@combine StickerPageState.Empty
                        val active = all.filterNot { it.isArchived }
                        // A habit archived or deleted meanwhile has no chip, so the page falls back to all.
                        val only = active.firstOrNull { it.id == filterId }
                        val weeks = stickerMonth(
                            habits = only?.let(::listOf) ?: all,
                            logs = logs,
                            schedules = ScheduleResolver.byHabit(schedules),
                            month = month,
                            today = day,
                            weekStart = weekStart,
                        )
                        val months = stickerMonths(all, day)
                        StickerPageState.Loaded(
                            habits = active,
                            filter = only?.id,
                            today = day,
                            month = month,
                            weeks = weeks,
                            canGoBack = month > months.start,
                            canGoForward = month < months.endInclusive,
                            selected = weeks.flatten().firstOrNull { it?.date == (pickedDay ?: day) },
                        )
                    }
                }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StickerPageState.Loading)

    fun retry() = loader.retry()

    fun previousMonth() = monthOffset.update { it - 1 }

    fun nextMonth() = monthOffset.update { it + 1 }

    fun showOnly(habitId: Long?) = filter.update { habitId }

    fun pick(date: LocalDate) = picked.update { date }
}
