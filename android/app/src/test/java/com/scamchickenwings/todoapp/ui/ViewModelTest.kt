package com.scamchickenwings.todoapp.ui

import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.time.TodayTicker
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarAccess
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.calendar.FakeGoogleCalendarApi
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.repository.CalendarRepository
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.data.repository.HabitBreakRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.reminder.FakeFocus
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Real repositories over an in-memory database, on Monday 14 December 2026, 09:00 until [moveTo]. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
abstract class ViewModelTest {
    protected val monday: LocalDate = LocalDate.of(2026, 12, 14)
    protected val clock = SettableClock(monday.atTime(9, 0))
    private val clockChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    protected val today = TodayProvider(clock)
    protected val ticker = TodayTicker(clock) { clockChanges }

    protected lateinit var db: AppDatabase
    internal lateinit var reminders: FakeReminders
    protected lateinit var habits: HabitRepository
    protected lateinit var breaks: HabitBreakRepository
    internal lateinit var focus: FakeFocus
    protected lateinit var todos: TodoRepository
    protected lateinit var categories: CategoryRepository
    protected lateinit var settings: SettingsRepository
    protected lateinit var calendar: CalendarRepository
    protected val google = FakeGoogleCalendarApi()
    protected val access = FakeCalendarAccess()
    protected val sync = FakeCalendarSyncScheduler()

    /** Collects like an open screen. */
    private val screen = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Before fun openDatabase() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        reminders = FakeReminders(db, clock)
        habits = HabitRepository(db, today, clock, reminders.repository, sync)
        breaks = HabitBreakRepository(db, today, clock, reminders.repository, sync)
        focus = FakeFocus(reminders.settings, habits, clock)
        todos = TodoRepository(db, clock, reminders.repository, sync)
        categories = CategoryRepository(db, clock)
        settings = SettingsRepository(reminders.settings, reminders.scheduler)
        calendar = CalendarRepository(db, reminders.settings, access, google, sync, today, clock)
    }

    @After fun closeDatabase() {
        screen.cancel()
        shadowOf(Looper.getMainLooper()).idle()
        db.close()
    }

    protected fun args(vararg values: Pair<String, Any?>) = SavedStateHandle(mapOf(*values))

    /** What a screen opens with after Android stopped the app in the background: only what fits in a Parcel. */
    @Suppress("RestrictedApi")
    protected fun SavedStateHandle.afterProcessDeath(): SavedStateHandle {
        val parcel = Parcel.obtain()
        parcel.writeBundle(savedStateProvider().saveState())
        parcel.setDataPosition(0)
        val restored = parcel.readBundle(ViewModelTest::class.java.classLoader)
        parcel.recycle()
        return SavedStateHandle.createHandle(restored, Bundle())
    }

    /** The clock is set, as by the system, so open screens notice. */
    protected fun moveTo(time: LocalDateTime) {
        clock.now = time
        clockChanges.tryEmit(Unit)
    }

    /** Runs the main thread until [condition] holds. */
    protected fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            check(System.nanoTime() < end) { "Timed out: $what" }
            Thread.sleep(2)
        }
    }

    /** Runs [block] beside the main thread, which keeps working for the ViewModels. */
    protected fun <T> await(block: suspend () -> T): T {
        val result = screen.async(Dispatchers.IO) { block() }
        waitUntil("a repository call") { result.isCompleted }
        return result.getCompleted()
    }

    /** Collected like a screen does; [Watched.await] returns the first value that fits. */
    protected inner class Watched<T>(private val flow: StateFlow<T>) {
        init {
            screen.launch { flow.collect { } }
        }

        fun await(what: String = "state", accept: (T) -> Boolean = { true }): T {
            waitUntil("$what, last was ${flow.value}") { accept(flow.value) }
            return flow.value
        }

        inline fun <reified S : T> loaded(crossinline accept: (S) -> Boolean = { true }): S =
            await(S::class.simpleName.orEmpty()) { it is S && accept(it) } as S
    }

    protected fun <T> StateFlow<T>.watch() = Watched(this)

    /** Everything sent, in order; [next] waits for one more. */
    protected inner class Events<T>(flow: Flow<T>) {
        val all = mutableListOf<T>()
        private var read = 0

        init {
            screen.launch { flow.collect { all += it } }
        }

        fun next(): T {
            waitUntil("event ${read + 1}, had $all") { all.size > read }
            return all[read++]
        }
    }

    protected fun <T> Flow<T>.record() = Events(this)

    /** Every read and write of [table] fails with an SQLiteException until [repair]. */
    protected fun breakTable(table: String) = rename(table, "${table}_away")

    protected fun repair(table: String) = rename("${table}_away", table)

    private fun rename(from: String, to: String) {
        // The old name stays in the triggers and foreign keys, so nothing else changes.
        db.openHelper.writableDatabase.run {
            execSQL("PRAGMA legacy_alter_table = ON")
            execSQL("ALTER TABLE `$from` RENAME TO `$to`")
        }
    }

    protected fun newHabit(
        name: String = "Read",
        target: Int = 1,
        daysMask: Int = 127,
        startDate: LocalDate = monday,
    ): Habit = await {
        val id = habits.create(
            HabitDraft(
                name = name, icon = "star", color = "#FF5C93", startDate = monday, targetCount = target, daysMask = daysMask,
            ),
        )
        if (startDate != monday) {
            // Only possible by time passing; written as if the habit had been added back then.
            db.openHelper.writableDatabase.run {
                execSQL("UPDATE habits SET start_date = '$startDate' WHERE id = $id")
                execSQL("UPDATE habit_schedules SET effective_from = '$startDate' WHERE habit_id = $id")
            }
        }
        habits.observeHabit(id).first()!!
    }

    /** A check-in on a past day, which the app itself never writes. */
    protected fun doneOn(habit: Habit, vararg days: LocalDate) = await {
        days.forEach {
            db.habitLogDao().insert(
                HabitLogEntity(habitId = habit.id, logDate = it, loggedAt = it.atTime(8, 0).toInstant(ZONE).toEpochMilli()),
            )
        }
    }

    protected companion object {
        val ZONE: ZoneOffset = ZoneOffset.ofHours(7)
    }

    class SettableClock(@Volatile var now: LocalDateTime) : Clock() {
        override fun getZone(): ZoneId = ZONE

        override fun withZone(zone: ZoneId): Clock = fixed(instant(), zone)

        override fun instant(): Instant = now.toInstant(ZONE)
    }
}
