package com.scamchickenwings.todoapp.ui.widget

import android.database.SQLException
import android.util.Log
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.ui.dashboard.TodayHabit
import com.scamchickenwings.todoapp.ui.dashboard.todayHabits
import com.scamchickenwings.todoapp.ui.dataCall
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.retryWhen

/** What the home screen widget shows (W01). */
sealed interface WidgetState {
    /** [habits] are the tiles of the Today screen, in the same order. */
    data class Loaded(val date: LocalDate, val habits: List<TodayHabit>, val theme: ThemeMode, val language: AppLanguage) :
        WidgetState
    data object Failed : WidgetState
}

/** The widget's ViewModel: it reads and writes through the same repositories as the Today screen. */
class WidgetSource
@Inject
constructor(
    private val habits: HabitRepository,
    private val settings: SettingsRepository,
    private val languages: LanguageRepository,
    private val ticker: TodayTicker,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<WidgetState> =
        ticker.observe()
            .flatMapLatest { today ->
                combine<_, _, _, _, WidgetState>(
                    habits.observeHabits(),
                    habits.observeLogsOn(today),
                    settings.themeMode,
                    languages.language,
                ) { list, logs, theme, language -> WidgetState.Loaded(today, todayHabits(list, logs, today), theme, language) }
            }
            .distinctUntilChanged()
            // F12: no "Try again" here, so it tries by itself.
            .retryWhen { cause, _ ->
                if (cause !is SQLException && cause !is IOException) return@retryWhen false
                Log.e("Widget", "Could not read today's habits", cause)
                emit(WidgetState.Failed)
                delay(1.minutes)
                true
            }

    /**
     * A tap on a sticker, as on the Today screen: one more check-in, or one less when it was [done].
     * [date] is the day the widget showed. The repository takes today only, so a widget that still
     * shows yesterday changes nothing, and the update after the tap shows the right day.
     */
    suspend fun toggle(habitId: Long, date: LocalDate, done: Boolean) {
        try {
            dataCall(Unit) { if (done) habits.undoCheckIn(habitId, date) else habits.checkIn(habitId, date) }
        } catch (_: HabitRuleException) {
            // Another day, deleted, or no longer due.
        }
    }
}
