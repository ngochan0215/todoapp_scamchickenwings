package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.HabitBreakEntity
import com.scamchickenwings.todoapp.domain.model.BreakRuleException
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * G03, the only writer of habit_breaks. One break at a time can be under way or ahead, so breaks never
 * overlap; the days of earlier ones stay as they were.
 */
@Singleton
class HabitBreakRepository
@Inject
constructor(
    private val db: AppDatabase,
    private val todayProvider: TodayProvider,
    private val clock: Clock,
    private val reminders: ReminderRepository,
    private val calendarSync: CalendarSyncScheduler,
) {
    private val dao = db.habitBreakDao()

    /** The break under way on [today] or the next one; null when none is planned. */
    fun observeOpen(today: LocalDate): Flow<HabitBreak?> =
        dao.observeAll().map { rows -> rows.firstOrNull { it.endDate >= today }?.toModel() }

    /** Plans a break, or moves the one that is not over yet. */
    suspend fun save(rest: HabitBreak) {
        val today = todayProvider.today()
        db.withTransaction {
            val saved = dao.getOpen(today)
            val errors = rest.validate(today, saved?.toModel())
            // Days of the break that are over keep being days off.
            val start = if (saved != null && saved.startDate < today) saved.startDate else rest.start
            if (errors.isNotEmpty()) throw BreakRuleException(errors)
            if (saved == null) {
                dao.insert(HabitBreakEntity(startDate = start, endDate = rest.end, createdAt = clock.millis()))
            } else {
                dao.update(saved.copy(startDate = start, endDate = rest.end))
            }
        }
        changed()
    }

    /** Ends the break under way, so habits count again from today, or calls off the next one. */
    suspend fun end() {
        val today = todayProvider.today()
        db.withTransaction {
            val saved = dao.getOpen(today) ?: return@withTransaction
            if (saved.startDate < today) dao.update(saved.copy(endDate = today.minusDays(1))) else dao.deleteById(saved.id)
        }
        changed()
    }

    private suspend fun changed() {
        reminders.refreshAll()
        calendarSync.requestSync()
    }
}
