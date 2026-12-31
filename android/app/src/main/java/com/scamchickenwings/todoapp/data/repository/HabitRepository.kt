package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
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
import com.scamchickenwings.todoapp.domain.stats.withBreakDays
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
        private val reminders: ReminderRepository,
        private val calendarSync: CalendarSyncScheduler,
) {
    private val habitDao = db.habitDao()
    private val scheduleDao = db.habitScheduleDao()
    private val logDao = db.habitLogDao()
    private val breakDao = db.habitBreakDao()

    /** habits that are not archived, in display order. */
    fun observeHabits(): Flow<List<Habit>> =
            habitDao.observeAll().map { list -> list.map { it.toModel() } }

    /** A12: archived habits for S09, most recently archived first. */
    fun observeArchived(): Flow<List<Habit>> =
            habitDao.observeArchived().map { list -> list.map { it.toModel() } }

    /** A03: emits null once the habit is deleted. */
    fun observeHabit(id: Long): Flow<Habit?> = habitDao.observeById(id).map { it?.toModel() }

    /** Every log of one habit, for its streaks and calendar (S07), with its days off (G03). */
    fun observeLogsOf(habitId: Long): Flow<List<HabitLog>> = withBreaks(
            logDao.observeForHabit(habitId),
            FIRST_DATE,
            LocalDate.MAX,
            habitDao.observeById(habitId).map { listOfNotNull(it) },
    )

    /** Schedule history of every habit (section 2a): past days are judged by the schedule they had. */
    fun observeSchedules(): Flow<List<HabitSchedule>> =
            scheduleDao.observeAll().map { list -> list.map { it.toModel() } }

    /** Logs of every habit on [date], to show which ones are checked in. */
    fun observeLogsOn(date: LocalDate): Flow<List<HabitLog>> =
            observeLogsBetween(date, date)

    /**
     * Logs of every habit from [from] to [to], both included: the week marks on the habit list. Habit
     * days in a break (G03) come as skipped, like every log this repository gives out.
     */
    fun observeLogsBetween(from: LocalDate, to: LocalDate): Flow<List<HabitLog>> =
            withBreaks(logDao.observeBetween(from, to), from, to, habitDao.observeEvery())

    private fun withBreaks(
            logs: Flow<List<HabitLogEntity>>,
            from: LocalDate,
            to: LocalDate,
            habits: Flow<List<HabitEntity>>,
    ): Flow<List<HabitLog>> =
            combine(logs, breakDao.observeAll(), habits, scheduleDao.observeAll()) { rows, breaks, all, schedules ->
                withBreakDays(
                        logs = rows.map { it.toModel() },
                        breaks = breaks.map { it.toModel() },
                        habits = all.map { it.toModel() },
                        schedules = schedules.map { it.toModel() },
                        from = from,
                        to = to,
                        today = todayProvider.today(),
                )
            }
                    .distinctUntilChanged()

    /** A01, A06. Returns the new habit's id. */
    suspend fun create(draft: HabitDraft): Long = insert(draft).also { announce(it) }

    /** [create] without [announce], as TodoRepository.insert. */
    internal suspend fun insert(draft: HabitDraft): Long {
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
                                    targetCount = draft.targetCount,
                                    sortOrder = habitDao.nextSortOrder(),
                                    createdAt = now,
                                    updatedAt = now,
                                    startTime = draft.startTime,
                                    endTime = draft.endTime,
                            ),
                    )
            scheduleDao.insert(
                    HabitScheduleEntity(
                            habitId = id,
                            effectiveFrom = draft.startDate,
                            daysMask = draft.daysMask,
                            targetCount = draft.targetCount,
                            createdAt = now,
                    ),
            )
            reminders.saveForHabit(id, draft.reminder)
            id
        }
    }

    /** Sets the alarm of a habit made by [insert] and sends it to the calendar. */
    internal suspend fun announce(id: Long) {
        reminders.refreshHabit(id)
        calendarSync.requestSync()
    }

    /** A schedule change applies from today on, so statistics of earlier days stay the same. */
    suspend fun update(id: Long, draft: HabitDraft) {
        val today = todayProvider.today()
        val now = clock.millis()
        val removedReminder = db.withTransaction {
            val habit = getOrThrow(id)
            requireValid(draft.validate(today, currentStartDate = habit.startDate))
            moveStartDate(habit, draft.startDate)
            if (draft.daysMask != habit.daysMask || draft.targetCount != habit.targetCount) {
                // A habit that has not started yet has no days to protect: change its first
                // schedule
                changeSchedule(
                        habit,
                        draft.daysMask,
                        draft.targetCount,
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
                            targetCount = draft.targetCount,
                            updatedAt = now,
                            startTime = draft.startTime,
                            endTime = draft.endTime,
                    ),
            )
            reminders.saveForHabit(id, draft.reminder)
        }
        removedReminder?.let { reminders.cancel(it) }
        reminders.refreshHabit(id)
        calendarSync.requestSync()
    }

    /**
     * logs, schedules and the reminder row go with it (CASCADE), so the alarm is cancelled first
     * (D07).
     */
    suspend fun delete(id: Long) {
        reminders.cancelForHabit(id)
        habitDao.deleteById(id)
        calendarSync.requestSync()
    }

    /**
     * A07, A16: one more check-in on [date], up to the habit's target; at the target it changes
     * nothing. [date] is the day the user sees on screen; it is rejected unless it is still today, so
     * a screen left open past midnight cannot check in the wrong day. A skipped day becomes done.
     * A14: a non-blank [note] is saved with it; null keeps the note already there.
     */
    suspend fun checkIn(habitId: Long, date: LocalDate, note: String? = null) {
        val cleanNote = cleanNote(note)
        requireToday(date)
        db.withTransaction {
            val habit = requireDue(habitId, date)
            val now = clock.millis()
            val log = logDao.get(habitId, date)
            when {
                log == null -> logDao.insert(
                        HabitLogEntity(habitId = habitId, logDate = date, note = cleanNote, loggedAt = now)
                )
                log.status == HabitLogEntity.STATUS_SKIPPED -> logDao.update(
                        log.copy(
                                status = HabitLogEntity.STATUS_DONE,
                                count = 1,
                                note = cleanNote ?: log.note,
                                loggedAt = now,
                        )
                )
                log.count < habit.targetCount -> logDao.update(
                        log.copy(count = log.count + 1, note = cleanNote ?: log.note, loggedAt = now)
                )
                cleanNote != null -> logDao.update(log.copy(note = cleanNote))
            }
        }
        reminders.refreshHabit(habitId) // D16: done for today, so the next reminder is a later day
    }

    /**
     * A13: skip today. It neither breaks nor adds to the streak; check-ins made today are dropped.
     * Today only, on a habit day, like [checkIn].
     */
    suspend fun skip(habitId: Long, date: LocalDate, note: String? = null) {
        val cleanNote = cleanNote(note)
        requireToday(date)
        db.withTransaction {
            requireDue(habitId, date)
            val skipped = HabitLogEntity(
                    habitId = habitId,
                    logDate = date,
                    status = HabitLogEntity.STATUS_SKIPPED,
                    count = 0,
                    note = cleanNote,
                    loggedAt = clock.millis(),
            )
            val log = logDao.get(habitId, date)
            if (log == null) logDao.insert(skipped) else logDao.update(skipped.copy(id = log.id, note = cleanNote ?: log.note))
        }
        reminders.refreshHabit(habitId)
    }

    /**
     * A08: takes back one check-in, or a skip, on [date] (today only). A habit counted several
     * times a day (A16) goes back one step; the last step removes the log.
     */
    suspend fun undoCheckIn(habitId: Long, date: LocalDate) {
        requireToday(date)
        db.withTransaction {
            val log = logDao.get(habitId, date) ?: return@withTransaction
            if (log.status == HabitLogEntity.STATUS_DONE && log.count > 1) {
                logDao.update(log.copy(count = log.count - 1))
            } else {
                logDao.delete(habitId, date)
            }
        }
        reminders.refreshHabit(habitId) // today's reminder comes back if its time is still ahead
    }

    /**
     * A12: an archived habit leaves Today, Habits and the weekly rate but keeps its history. Its
     * alarm is cancelled, and set again by [restore]; the reminder itself is kept.
     */
    suspend fun archive(id: Long) = setArchived(id, true)

    /** A12: back on the list, in its old place. */
    suspend fun restore(id: Long) = setArchived(id, false)

    private suspend fun setArchived(id: Long, archived: Boolean) {
        getOrThrow(id)
        habitDao.setArchived(id, archived, clock.millis())
        reminders.refreshHabit(id)
        calendarSync.requestSync()
    }

    /** Every log of every habit up to [date]: streaks and the monthly heatmap look back to the start. */
    fun observeLogsUpTo(date: LocalDate): Flow<List<HabitLog>> = observeLogsBetween(FIRST_DATE, date)

    /** A15: [ids] in their new display order; habits left out keep their place after them. */
    suspend fun reorder(ids: List<Long>) {
        db.withTransaction { ids.forEachIndexed { index, id -> habitDao.updateSortOrder(id, index) } }
    }

    private suspend fun requireDue(habitId: Long, date: LocalDate): HabitEntity {
        val habit = getOrThrow(habitId)
        if (date < habit.startDate) throw HabitRuleException(HabitError.NOT_STARTED)
        if (!DaysMask.contains(habit.daysMask, date.dayOfWeek))
                throw HabitRuleException(HabitError.NOT_SCHEDULED)
        return habit
    }

    private fun cleanNote(note: String?): String? {
        val clean = note.trimToNull() ?: return null
        if (clean.length > HabitDraft.MAX_NOTE_LENGTH) throw HabitRuleException(HabitError.NOTE_TOO_LONG)
        return clean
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
            targetCount: Int,
            effectiveFrom: LocalDate,
            now: Long
    ) {
        val sameDay = scheduleDao.getStartingOn(habit.id, effectiveFrom)
        if (sameDay != null) {
            scheduleDao.update(sameDay.copy(daysMask = daysMask, targetCount = targetCount))
        } else {
            scheduleDao.insert(
                    HabitScheduleEntity(
                            habitId = habit.id,
                            effectiveFrom = effectiveFrom,
                            daysMask = daysMask,
                            targetCount = targetCount,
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

    private companion object {
        /** Before any log; dates are compared as yyyy-MM-dd text. */
        val FIRST_DATE: LocalDate = LocalDate.of(1970, 1, 1)
    }
}
