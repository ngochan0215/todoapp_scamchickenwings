package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitLog
import com.scamchickenwings.todoapp.domain.model.HabitSchedule
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The only writer of habits, habit_schedules and habit_logs. Writes throw [HabitRuleException] when
 * a rule is broken.
 */
@Singleton
class HabitRepository
@Inject
constructor(
        private val db: AppDatabase,
        private val todayProvider: TodayProvider,
        private val clock: Clock,
) {
    private val habitDao = db.habitDao()
    private val scheduleDao = db.habitScheduleDao()
    private val logDao = db.habitLogDao()

    /** habits that are not archived, in display order. */
    fun observeHabits(): Flow<List<Habit>> =
            habitDao.observeAll().map { list -> list.map { it.toModel() } }

    /** A03: emits null once the habit is deleted. */
    fun observeHabit(id: Long): Flow<Habit?> = habitDao.observeById(id).map { it?.toModel() }

    /** Every log of one habit, for its streaks and calendar (S07). */
    fun observeLogsOf(habitId: Long): Flow<List<HabitLog>> =
            logDao.observeForHabit(habitId).map { list -> list.map { it.toModel() } }

    /** Schedule history of every habit (section 2a): past days are judged by the schedule they had. */
    fun observeSchedules(): Flow<List<HabitSchedule>> =
            scheduleDao.observeAll().map { list -> list.map { it.toModel() } }

    /** Logs of every habit on [date], to show which ones are checked in. */
    fun observeLogsOn(date: LocalDate): Flow<List<HabitLog>> =
            observeLogsBetween(date, date)

    /** Logs of every habit from [from] to [to], both included: the week marks on the habit list. */
    fun observeLogsBetween(from: LocalDate, to: LocalDate): Flow<List<HabitLog>> =
            logDao.observeBetween(from, to).map { list -> list.map { it.toModel() } }

    /** A01, A06. Returns the new habit's id. */
    suspend fun create(draft: HabitDraft): Long {
        requireValid(draft.validate(todayProvider.today()))
        val now = clock.millis()
        return db.withTransaction {
            val id =
                    habitDao.insert(
                            HabitEntity(
                                    name = draft.name.trim(),
                                    description = draft.description.trimToNull(),
                                    icon = draft.icon,
                                    color = draft.color,
                                    daysMask = draft.daysMask,
                                    startDate = draft.startDate,
                                    sortOrder = habitDao.nextSortOrder(),
                                    createdAt = now,
                                    updatedAt = now,
                            ),
                    )
            scheduleDao.insert(
                    HabitScheduleEntity(
                            habitId = id,
                            effectiveFrom = draft.startDate,
                            daysMask = draft.daysMask,
                            createdAt = now,
                    ),
            )
            id
        }
    }

    /** A schedule change applies from today on, so statistics of earlier days stay the same. */
    suspend fun update(id: Long, draft: HabitDraft) {
        val today = todayProvider.today()
        val now = clock.millis()
        db.withTransaction {
            val habit = getOrThrow(id)
            requireValid(draft.validate(today, currentStartDate = habit.startDate))
            moveStartDate(habit, draft.startDate)
            if (draft.daysMask != habit.daysMask) {
                // A habit that has not started yet has no days to protect: change its first
                // schedule
                changeSchedule(
                        habit,
                        draft.daysMask,
                        effectiveFrom = maxOf(today, draft.startDate),
                        now
                )
            }
            habitDao.update(
                    habit.copy(
                            name = draft.name.trim(),
                            description = draft.description.trimToNull(),
                            icon = draft.icon,
                            color = draft.color,
                            daysMask = draft.daysMask,
                            startDate = draft.startDate,
                            updatedAt = now,
                    ),
            )
        }
    }

    /**
     * logs, schedules and the reminder row go with it (CASCADE). Step 6 must cancel the alarm here
     * first.
     */
    suspend fun delete(id: Long) = habitDao.deleteById(id)

    /**
     * [date] is the day the user sees on screen; it is rejected unless it is still today, so a
     * screen left open past midnight cannot check in the wrong day. Checking in twice changes
     * nothing.
     */
    suspend fun checkIn(habitId: Long, date: LocalDate) {
        requireToday(date)
        db.withTransaction {
            val habit = getOrThrow(habitId)
            if (date < habit.startDate) throw HabitRuleException(HabitError.NOT_STARTED)
            if (!DaysMask.contains(habit.daysMask, date.dayOfWeek))
                    throw HabitRuleException(HabitError.NOT_SCHEDULED)

            val log = logDao.get(habitId, date)
            if (log == null) {
                logDao.insert(
                        HabitLogEntity(habitId = habitId, logDate = date, loggedAt = clock.millis())
                )
            } else if (log.status == HabitLogEntity.STATUS_SKIPPED) {
                logDao.update(
                        log.copy(
                                status = HabitLogEntity.STATUS_DONE,
                                count = 1,
                                loggedAt = clock.millis()
                        )
                )
            }
        }
    }

    /** today only, like [checkIn]. */
    suspend fun undoCheckIn(habitId: Long, date: LocalDate) {
        requireToday(date)
        logDao.delete(habitId, date)
    }

    /** Keeps start_date equal to effective_from of the first schedule row. */
    private suspend fun moveStartDate(habit: HabitEntity, newStart: LocalDate) {
        if (newStart == habit.startDate) return
        if (newStart > habit.startDate && logDao.existsBefore(habit.id, newStart)) {
            throw HabitRuleException(HabitError.START_DATE_AFTER_CHECK_IN)
        }
        // Moving later: the schedule in effect on the new date becomes the first one. Moving
        // earlier: there is none, so extend the first.
        val first =
                scheduleDao.getEffectiveOn(habit.id, newStart)
                        ?: scheduleDao.getForHabit(habit.id).first()
        scheduleDao.deleteBefore(habit.id, first.effectiveFrom)
        scheduleDao.update(first.copy(effectiveFrom = newStart))
    }

    private suspend fun changeSchedule(
            habit: HabitEntity,
            daysMask: Int,
            effectiveFrom: LocalDate,
            now: Long
    ) {
        val sameDay = scheduleDao.getStartingOn(habit.id, effectiveFrom)
        if (sameDay != null) {
            scheduleDao.update(sameDay.copy(daysMask = daysMask))
        } else {
            scheduleDao.insert(
                    HabitScheduleEntity(
                            habitId = habit.id,
                            effectiveFrom = effectiveFrom,
                            daysMask = daysMask,
                            targetCount = habit.targetCount,
                            createdAt = now,
                    ),
            )
        }
    }

    private suspend fun getOrThrow(id: Long): HabitEntity =
            habitDao.getById(id) ?: throw HabitRuleException(HabitError.NOT_FOUND)

    private fun requireToday(date: LocalDate) {
        if (date != todayProvider.today()) throw HabitRuleException(HabitError.NOT_TODAY)
    }

    private fun requireValid(errors: Set<HabitError>) {
        if (errors.isNotEmpty()) throw HabitRuleException(errors)
    }

    private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }
}
