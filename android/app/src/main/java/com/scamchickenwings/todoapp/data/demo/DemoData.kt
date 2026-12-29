package com.scamchickenwings.todoapp.data.demo

import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.core.util.TextNormalizer
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.CategoryEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * F09: a month and more of habits and todos, so the charts, streaks and stickers have something to
 * show. The pattern is fixed, not random, so the demo looks the same every time. Every date counts
 * back from today, and today itself is left open for the user to try.
 */
internal class DemoData(private val db: AppDatabase, private val content: DemoContent, private val clock: Clock) {
    private val today = LocalDate.now(clock)
    private val now = clock.millis()

    suspend fun insert() {
        insertHabits()
        insertTodos()
    }

    private suspend fun insertHabits() {
        // A streak of 12 now, after a missed day: the 7-day milestone is earned, the best is 15.
        val read = habit(R.string.demo_habit_read, "book-open", "#FF5C93", startedDaysAgo = 41)
        log(read) { daysAgo -> if (daysAgo == 13 || daysAgo == 29) null else 1 }
        db.reminderDao().insert(ReminderEntity(habitId = read.id, remindTime = LocalTime.of(21, 0), createdAt = now))

        // Counted: some days stop short of the target, so they are not completed.
        val water = habit(R.string.demo_habit_water, "droplets", "#4DA8FF", startedDaysAgo = 34, target = 8)
        log(water) { daysAgo -> if (daysAgo % 6 == 2) 5 else 8 }

        // Twice a week at first, then three times: old weeks keep the schedule they had.
        val changedOn = today.minusDays(18)
        val gym = habit(
            R.string.demo_habit_gym, "dumbbell", "#C8F03C", startedDaysAgo = 38,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            before = Earlier(setOf(DayOfWeek.TUESDAY, DayOfWeek.SATURDAY), until = changedOn),
        )
        log(gym, skippedDaysAgo = 8..9, skipNote = content.text(R.string.demo_skip_note)) { daysAgo ->
            if (daysAgo in 22..24) null else 1
        }

        val english = habit(
            R.string.demo_habit_english, "languages", "#FF8A3D", startedDaysAgo = 36,
            days = DayOfWeek.entries.toSet() - setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
        )
        log(english) { daysAgo -> if (daysAgo % 9 == 4) null else 1 }

        // The hard one: broken yesterday, so it shows the comeback line.
        val sleep = habit(R.string.demo_habit_sleep, "moon", "#7B6CFF", startedDaysAgo = 32)
        log(sleep) { daysAgo -> if (daysAgo == 1 || daysAgo % 4 == 3) null else 1 }
    }

    private class Earlier(val days: Set<DayOfWeek>, val until: LocalDate)

    private suspend fun habit(
        name: Int,
        icon: String,
        color: String,
        startedDaysAgo: Long,
        days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
        target: Int = 1,
        before: Earlier? = null,
    ): HabitEntity {
        val start = today.minusDays(startedDaysAgo)
        val createdAt = millisAt(start, LocalTime.of(8, 0))
        val habit = HabitEntity(
            name = content.text(name),
            icon = icon,
            color = color,
            daysMask = DaysMask.of(days),
            startDate = start,
            sortOrder = db.habitDao().nextSortOrder(),
            targetCount = target,
            createdAt = createdAt,
            updatedAt = createdAt,
        )
        val id = db.habitDao().insert(habit)
        suspend fun schedule(from: LocalDate, on: Set<DayOfWeek>) = db.habitScheduleDao().insert(
            HabitScheduleEntity(
                habitId = id, effectiveFrom = from, daysMask = DaysMask.of(on), targetCount = target,
                createdAt = millisAt(from, LocalTime.of(8, 0)),
            ),
        )
        if (before != null) schedule(start, before.days)
        schedule(before?.until ?: start, days)
        return habit.copy(id = id)
    }

    /** One log per scheduled day up to yesterday. [count] gives the check-ins that day, or null when it was missed. */
    private suspend fun log(
        habit: HabitEntity,
        skippedDaysAgo: IntRange = IntRange.EMPTY,
        skipNote: String? = null,
        count: (daysAgo: Int) -> Int?,
    ) {
        for (daysAgo in ChronoUnit.DAYS.between(habit.startDate, today).toInt() downTo 1) {
            val date = today.minusDays(daysAgo.toLong())
            val schedule = checkNotNull(db.habitScheduleDao().getEffectiveOn(habit.id, date))
            if (!DaysMask.contains(schedule.daysMask, date.dayOfWeek)) continue
            val skipped = daysAgo in skippedDaysAgo
            val done = if (skipped) 0 else count(daysAgo) ?: continue
            db.habitLogDao().insert(
                HabitLogEntity(
                    habitId = habit.id,
                    logDate = date,
                    status = if (skipped) HabitLogEntity.STATUS_SKIPPED else HabitLogEntity.STATUS_DONE,
                    count = done,
                    note = skipNote.takeIf { skipped },
                    loggedAt = millisAt(date, LocalTime.of(20, 0)),
                ),
            )
        }
    }

    private suspend fun insertTodos() {
        val university = category(content.university, "book-open")
        val trip = category(content.trip, "star")
        val high = TodoEntity.PRIORITY_HIGH
        val low = TodoEntity.PRIORITY_LOW

        todo(R.string.demo_todo_report, due = today.minusDays(2), priority = high, category = university)
        todo(R.string.demo_todo_library, due = today.minusDays(1))
        todo(R.string.demo_todo_homework, due = today, priority = high, category = university)
        todo(R.string.demo_todo_groceries, due = today)
        todo(
            R.string.demo_todo_meeting, due = today.plusDays(1), time = LocalTime.of(9, 0), end = LocalTime.of(10, 30),
            category = university,
        )
        val plantDays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)
        todo(
            R.string.demo_todo_plants,
            due = plantDays.minOf { today.plusDays(1).with(TemporalAdjusters.nextOrSame(it)) },
            priority = low,
            repeat = plantDays,
        )
        todo(R.string.demo_todo_ferry, due = today.plusDays(5), priority = high, category = trip)
        todo(R.string.demo_todo_bus_pass, due = today.plusDays(20))
        todo(R.string.demo_todo_packing, category = trip)
        todo(R.string.demo_todo_sunscreen, category = trip, doneDaysAgo = 1)
        todo(R.string.demo_todo_hotel, category = trip, doneDaysAgo = 4)
        todo(R.string.demo_todo_slides, category = university, doneDaysAgo = 3)
        todo(R.string.demo_todo_electricity, doneDaysAgo = 8)
        todo(R.string.demo_todo_course, category = university, doneDaysAgo = 15)
        todo(R.string.demo_todo_bike, doneDaysAgo = 24)
    }

    /** A category the user already has with this name is used as it is, because names are unique. */
    private suspend fun category(name: String, icon: String): Long {
        val dao = db.categoryDao()
        dao.getAll().firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it.id }
        return dao.insert(
            CategoryEntity(name = name, icon = icon, sortOrder = dao.nextSortOrder(), createdAt = now, updatedAt = now),
        )
    }

    private suspend fun todo(
        title: Int,
        due: LocalDate? = null,
        time: LocalTime? = null,
        end: LocalTime? = null,
        priority: Int = TodoEntity.PRIORITY_MEDIUM,
        repeat: Set<DayOfWeek>? = null,
        category: Long? = null,
        doneDaysAgo: Long? = null,
    ) {
        val text = content.text(title)
        val doneAt = doneDaysAgo?.let { millisAt(today.minusDays(it), LocalTime.of(17, 0)) }
        val createdAt = listOfNotNull(
            due?.minusDays(3)?.let { millisAt(it, LocalTime.of(9, 0)) },
            doneAt?.let { it - DAY_MS },
            now,
        ).min()
        db.todoDao().insert(
            TodoEntity(
                title = text,
                titleSearch = TextNormalizer.normalize(text),
                priority = priority,
                dueDate = due,
                dueTime = time,
                endTime = end,
                repeatDaysMask = repeat?.let(DaysMask::of),
                categoryId = category,
                isDone = doneAt != null,
                doneAt = doneAt,
                createdAt = createdAt,
                updatedAt = doneAt ?: createdAt,
            ),
        )
    }

    private fun millisAt(date: LocalDate, time: LocalTime): Long =
        date.atTime(time).atZone(clock.zone).toInstant().toEpochMilli()

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
