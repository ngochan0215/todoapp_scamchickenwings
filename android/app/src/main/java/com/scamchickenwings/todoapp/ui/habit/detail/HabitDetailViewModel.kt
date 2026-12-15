package com.scamchickenwings.todoapp.ui.habit.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.stats.HabitHistory
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.domain.stats.StreakCalculator
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.monthGrid
import com.scamchickenwings.todoapp.ui.habit.monthRange
import com.scamchickenwings.todoapp.ui.habit.scheduleOf
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.navigation.HabitDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HabitDetailState {
    data object Loading : HabitDetailState
    data object Failed : HabitDetailState

    /** The habit no longer exists: it was just deleted, or the link was stale. The screen closes. */
    data object Gone : HabitDetailState

    data class Loaded(
        val habit: Habit,
        val today: LocalDate,
        val stamp: StampState,
        /** When today was checked in, in epoch ms; null when it wasn't. */
        val checkedInAt: Long?,
        val month: YearMonth,
        val weeks: List<List<WeekDay?>>,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        /** A09 and A10, judged by each day's own schedule. */
        val currentStreak: Int,
        val bestStreak: Int,
        /** Percent of this month's due days completed so far; null when none were due ("–"). */
        val monthPercent: Int?,
    ) : HabitDetailState
}

/** S07: one habit, today's check-in (A07, A08), its streaks (A09, A10), month calendar (A11) and delete (A05). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HabitRepository,
    todayProvider: TodayProvider,
    ticker: TodayTicker,
) : ViewModel() {
    private val habitId = savedStateHandle.toRoute<HabitDetailRoute>().habitId

    /** Moves on at midnight and after a clock change (F11). */
    private val today: StateFlow<LocalDate> =
        ticker.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), todayProvider.today())

    // Settings.weekStartDay has no repository yet (F03), so the default Monday is used.
    private val weekStart = Settings().weekStartDay

    /** Months back (negative) or ahead of the current one, so a new month moves the calendar with it. */
    private val monthOffset = MutableStateFlow(0L)

    val state: StateFlow<HabitDetailState> =
        combine(today, monthOffset) { day, offset -> day to YearMonth.from(day).plusMonths(offset) }
            .flatMapLatest { (day, m) ->
                combine(
                    repository.observeHabit(habitId),
                    repository.observeLogsOf(habitId),
                    repository.observeSchedules(),
                ) { habit, logs, allSchedules ->
                    if (habit == null) return@combine HabitDetailState.Gone
                    val todayLog = logs.firstOrNull { it.date == day }
                    val schedules = allSchedules.filter { it.habitId == habitId }
                    val schedule = scheduleOf(habit, ScheduleResolver.byHabit(schedules))
                    val history = HabitHistory(habit.startDate, schedules.ifEmpty { listOf(currentRow(habit)) }, logs)
                    val thisMonth = YearMonth.from(day)
                    val range = monthRange(habit, day)
                    HabitDetailState.Loaded(
                        habit = habit,
                        today = day,
                        stamp = stampState(habit, todayLog, day),
                        checkedInAt = todayLog?.takeIf { it.status == HabitLogStatus.DONE }?.loggedAt,
                        month = m,
                        weeks = monthGrid(habit, logs, m, day, weekStart, schedule),
                        canGoBack = m > range.start,
                        canGoForward = m < range.endInclusive,
                        currentStreak = StreakCalculator.current(history, day),
                        bestStreak = StreakCalculator.best(history, day),
                        monthPercent = WeeklyStats.rate(
                            listOf(history),
                            List(thisMonth.lengthOfMonth()) { thisMonth.atDay(it + 1) },
                            day,
                        ).percent,
                    )
                }
            }
            .catch { emit(HabitDetailState.Failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitDetailState.Loading)

    private val _errors = Channel<HabitError?>(Channel.BUFFERED)

    /** A failed check-in, undo or delete, for the snackbar. */
    val errors: Flow<HabitError?> = _errors.receiveAsFlow()

    fun previousMonth() = monthOffset.update { it - 1 }

    fun nextMonth() = monthOffset.update { it + 1 }

    fun checkIn() = run { repository.checkIn(habitId, today.value) }

    fun undoCheckIn() = run { repository.undoCheckIn(habitId, today.value) }

    /** The habit Flow then emits null and the screen closes (state [HabitDetailState.Gone]). */
    fun delete() = run { repository.delete(habitId) }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: HabitRuleException) {
                _errors.send(e.errors.firstOrNull())
            }
        }
    }
}

/** The habit's current days as one schedule row, for a habit with no history rows. */
private fun currentRow(habit: Habit) = HabitSchedule(habit.id, habit.startDate, habit.daysMask, habit.targetCount)
