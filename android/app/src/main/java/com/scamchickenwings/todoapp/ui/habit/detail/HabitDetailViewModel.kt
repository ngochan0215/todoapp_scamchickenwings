package com.scamchickenwings.todoapp.ui.habit.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitBreakRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.ReminderRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLogStatus
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.stats.Comeback
import com.scamchickenwings.todoapp.domain.stats.HabitHistory
import com.scamchickenwings.todoapp.domain.stats.Milestone
import com.scamchickenwings.todoapp.domain.stats.Milestones
import com.scamchickenwings.todoapp.domain.stats.ScheduleResolver
import com.scamchickenwings.todoapp.domain.stats.StreakCalculator
import com.scamchickenwings.todoapp.domain.stats.WeeklyStats
import com.scamchickenwings.todoapp.ui.DataLoader
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekDay
import com.scamchickenwings.todoapp.ui.habit.monthGrid
import com.scamchickenwings.todoapp.ui.habit.monthRange
import com.scamchickenwings.todoapp.ui.habit.scheduleOf
import com.scamchickenwings.todoapp.ui.habit.stampState
import com.scamchickenwings.todoapp.ui.navigation.HabitDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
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
        /** Today's check-ins (A16) and today's note (A14). */
        val todayCount: Int,
        val todayNote: String?,
        val month: YearMonth,
        val weeks: List<List<WeekDay?>>,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
        /** A09 and A10, judged by each day's own schedule. */
        val currentStreak: Int,
        val bestStreak: Int,
        /** G10. */
        val milestones: List<Milestone>,
        /** G11: set only after a streak was broken. */
        val comeback: Comeback?,
        /** Percent of this month's due days completed so far; null when none were due ("–"). */
        val monthPercent: Int?,
        /** D01: null when there is none or it is off. */
        val remindTime: LocalTime?,
        /** G03: skipped only because today is a day off, so there is no skip to undo. */
        val onBreak: Boolean = false,
    ) : HabitDetailState
}

sealed interface HabitDetailEvent {
    /** One more check-in on a habit counted several times a day: the snackbar offers Undo. */
    data object Counted : HabitDetailEvent
    data object Archived : HabitDetailEvent
    data class Failed(val error: HabitError?) : HabitDetailEvent
}

/** S07: one habit, today's check-in (A07, A08) or skip (A13) with a note (A14), its count (A16), its
 * streaks (A09, A10), milestones (G10) and comeback line (G11), month calendar (A11), archive (A12) and delete (A05).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HabitRepository,
    reminders: ReminderRepository,
    breaks: HabitBreakRepository,
    settings: SettingsRepository,
    todayProvider: TodayProvider,
    ticker: TodayTicker,
) : ViewModel() {
    private val habitId = savedStateHandle.toRoute<HabitDetailRoute>().habitId

    /** Moves on at midnight and after a clock change (F11). */
    private val today: StateFlow<LocalDate> =
        ticker.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), todayProvider.today())

    /** Months back (negative) or ahead of the current one, so a new month moves the calendar with it. */
    private val monthOffset = MutableStateFlow(0L)

    private val loader = DataLoader()

    val state: StateFlow<HabitDetailState> =
        loader.load<HabitDetailState>(HabitDetailState.Loading, HabitDetailState.Failed) {
            combine(today, monthOffset, settings.weekStartDay) { day, offset, weekStart ->
                Triple(day, YearMonth.from(day).plusMonths(offset), weekStart)
            }
                .flatMapLatest { (day, m, weekStart) ->
                    combine(
                        repository.observeHabit(habitId),
                        repository.observeLogsOf(habitId),
                        repository.observeSchedules(),
                        reminders.observeForHabit(habitId),
                        breaks.observeOpen(day),
                    ) { habit, logs, allSchedules, reminder, rest ->
                        if (habit == null) return@combine HabitDetailState.Gone
                        val todayLog = logs.firstOrNull { it.date == day }
                        val schedules = allSchedules.filter { it.habitId == habitId }
                        val schedule = scheduleOf(habit, ScheduleResolver.byHabit(schedules))
                        val history = HabitHistory(habit.startDate, schedules.ifEmpty { listOf(currentRow(habit)) }, logs)
                        val thisMonth = YearMonth.from(day)
                        val range = monthRange(habit, day)
                        val stamp = stampState(habit, todayLog, day)
                        val current = StreakCalculator.current(history, day)
                        val best = StreakCalculator.best(history, day)
                        HabitDetailState.Loaded(
                            habit = habit,
                            today = day,
                            stamp = stamp,
                            checkedInAt = todayLog?.takeIf { it.status == HabitLogStatus.DONE }?.loggedAt,
                            todayCount = todayLog?.takeIf { it.status == HabitLogStatus.DONE }?.count ?: 0,
                            todayNote = todayLog?.note,
                            month = m,
                            weeks = monthGrid(habit, logs, m, day, weekStart, schedule),
                            canGoBack = m > range.start,
                            canGoForward = m < range.endInclusive,
                            currentStreak = current,
                            bestStreak = best,
                            milestones = Milestones.of(current, best),
                            comeback = Comeback.of(
                                habit = habit,
                                currentStreak = current,
                                bestStreak = best,
                                today = day,
                                openToday = stamp == StampState.Due || stamp == StampState.Partial,
                                rest = rest,
                            ),
                            monthPercent = WeeklyStats.rate(
                                listOf(history),
                                List(thisMonth.lengthOfMonth()) { thisMonth.atDay(it + 1) },
                                day,
                            ).percent,
                            remindTime = reminder?.takeIf { it.enabled }?.time,
                            onBreak = todayLog?.onBreak == true,
                        )
                    }
                }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitDetailState.Loading)

    fun retry() = loader.retry()

    private val _events = Channel<HabitDetailEvent>(Channel.BUFFERED)

    /** Snackbars, and closing the screen after archiving. */
    val events: Flow<HabitDetailEvent> = _events.receiveAsFlow()

    fun previousMonth() = monthOffset.update { it - 1 }

    fun nextMonth() = monthOffset.update { it + 1 }

    /** A07; with a target above one (A16), one more and a snackbar to take it back. */
    fun checkIn(note: String? = null) = run {
        repository.checkIn(habitId, today.value, note)
        val loaded = state.value as? HabitDetailState.Loaded
        if (loaded != null && loaded.habit.targetCount > 1) HabitDetailEvent.Counted else null
    }

    /** A13, from the check-in sheet. */
    fun skip(note: String) = run {
        repository.skip(habitId, today.value, note)
        null
    }

    /** A08: one check-in back, or the skip. */
    fun undoCheckIn() = run {
        repository.undoCheckIn(habitId, today.value)
        null
    }

    /** A12: the habit leaves the list, so the screen closes. */
    fun archive() = run {
        repository.archive(habitId)
        HabitDetailEvent.Archived
    }

    /** The habit Flow then emits null and the screen closes (state [HabitDetailState.Gone]). */
    fun delete() = run {
        repository.delete(habitId)
        null
    }

    private fun run(block: suspend () -> HabitDetailEvent?) {
        viewModelScope.launch {
            val event = try {
                dataCall(failed = HabitDetailEvent.Failed(null), block)
            } catch (e: HabitRuleException) {
                HabitDetailEvent.Failed(e.errors.firstOrNull())
            }
            if (event != null) _events.send(event)
        }
    }
}

/** The habit's current days as one schedule row, for a habit with no history rows. */
private fun currentRow(habit: Habit) = HabitSchedule(habit.id, habit.startDate, habit.daysMask, habit.targetCount)
