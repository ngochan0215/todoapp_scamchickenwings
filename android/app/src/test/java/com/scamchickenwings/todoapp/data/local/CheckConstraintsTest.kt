package com.scamchickenwings.todoapp.data.local

import android.database.sqlite.SQLiteException
import androidx.room.Room
import com.scamchickenwings.todoapp.data.local.entity.CalendarEventEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitLogEntity
import com.scamchickenwings.todoapp.data.local.entity.HabitScheduleEntity
import com.scamchickenwings.todoapp.data.local.entity.ReminderEntity
import com.scamchickenwings.todoapp.data.local.entity.TodoEntity
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The CHECK constraints of the design doc, kept as triggers: each rule rejects bad rows on insert and update. */
@RunWith(RobolectricTestRunner::class)
class CheckConstraintsTest {
    private val day = LocalDate.of(2026, 12, 14)

    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
    }

    @After fun tearDown() = db.close()

    @Test fun `every table has an insert and an update trigger`() {
        val cursor = db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'trigger' ORDER BY name")
        val names = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        cursor.close()
        val expected = listOf("calendar_events", "categories", "habit_breaks", "habit_logs", "habit_schedules", "habits", "reminders", "todos")
            .flatMap { listOf("${it}_check_insert", "${it}_check_update") }
        assertEquals(expected.sorted(), names)
    }

    // calendar_events

    @Test fun `calendar_events belong to a todo or a habit, not both or neither`() = runBlocking {
        val dao = db.calendarEventDao()
        dao.insert(CalendarEventEntity(todoId = 1, googleEventId = "a"))
        dao.insert(CalendarEventEntity(habitId = 1, googleEventId = "b"))
        for (bad in listOf(
            CalendarEventEntity(googleEventId = "c"),
            CalendarEventEntity(todoId = 2, habitId = 2, googleEventId = "d"),
        )) {
            try {
                dao.insert(bad)
                fail("Accepted $bad")
            } catch (e: SQLiteException) {
                // expected
            }
        }
    }

    // habits

    @Test fun `habits accept a valid row and reject a blank name, a bad mask or a zero target`() = runBlocking {
        val dao = db.habitDao()
        dao.insert(habit())
        assertRejected { dao.insert(habit(name = "   ")) }
        assertRejected { dao.insert(habit(daysMask = 0)) }
        assertRejected { dao.insert(habit(daysMask = 128)) }
        assertRejected { dao.insert(habit(targetCount = 0)) }
    }

    @Test fun `habits reject a bad update`() = runBlocking {
        val dao = db.habitDao()
        val id = dao.insert(habit())
        assertRejected { dao.update(habit().copy(id = id, name = "")) }
    }

    // habit_logs

    @Test fun `habit logs pair done with a count and skipped with zero`() = runBlocking {
        val dao = db.habitLogDao()
        val habitId = db.habitDao().insert(habit())
        dao.insert(log(habitId, day, status = HabitLogEntity.STATUS_DONE, count = 1))
        dao.insert(log(habitId, day.plusDays(1), status = HabitLogEntity.STATUS_SKIPPED, count = 0))
        assertRejected { dao.insert(log(habitId, day.plusDays(2), status = HabitLogEntity.STATUS_DONE, count = 0)) }
        assertRejected { dao.insert(log(habitId, day.plusDays(3), status = HabitLogEntity.STATUS_SKIPPED, count = 1)) }
        assertRejected { dao.insert(log(habitId, day.plusDays(4), status = 3, count = 1)) }
    }

    @Test fun `habit logs reject a bad update`() = runBlocking {
        val dao = db.habitLogDao()
        val habitId = db.habitDao().insert(habit())
        val id = dao.insert(log(habitId, day, status = HabitLogEntity.STATUS_DONE, count = 1))
        assertRejected { dao.update(log(habitId, day, status = HabitLogEntity.STATUS_SKIPPED, count = 1).copy(id = id)) }
    }

    // habit_schedules

    @Test fun `habit schedules reject a bad mask or a zero target`() = runBlocking {
        val dao = db.habitScheduleDao()
        val habitId = db.habitDao().insert(habit())
        dao.insert(schedule(habitId, day))
        assertRejected { dao.insert(schedule(habitId, day.plusDays(1), daysMask = 0)) }
        assertRejected { dao.insert(schedule(habitId, day.plusDays(2), daysMask = 128)) }
        assertRejected { dao.insert(schedule(habitId, day.plusDays(3), targetCount = 0)) }
    }

    @Test fun `habit schedules reject a bad update`() = runBlocking {
        val dao = db.habitScheduleDao()
        val habitId = db.habitDao().insert(habit())
        val id = dao.insert(schedule(habitId, day))
        assertRejected { dao.update(schedule(habitId, day, daysMask = 0).copy(id = id)) }
    }

    // todos

    @Test fun `todos accept valid rows`() = runBlocking {
        val dao = db.todoDao()
        dao.insert(todo())
        dao.insert(todo(dueDate = day, dueTime = LocalTime.of(8, 0), repeatDaysMask = 127))
        dao.insert(todo(isDone = true, doneAt = 1L))
        Unit
    }

    @Test fun `todos reject a blank title or a priority outside 0 to 2`() = runBlocking {
        val dao = db.todoDao()
        assertRejected { dao.insert(todo(title = "  ")) }
        assertRejected { dao.insert(todo(priority = -1)) }
        assertRejected { dao.insert(todo(priority = 3)) }
    }

    @Test fun `todos reject an end time without a start or not after it`() = runBlocking {
        val dao = db.todoDao()
        val timed = todo(dueDate = day, dueTime = LocalTime.of(8, 0))
        dao.insert(timed.copy(endTime = LocalTime.of(9, 30)))
        assertRejected { dao.insert(timed.copy(endTime = LocalTime.of(8, 0))) }
        assertRejected { dao.insert(todo(dueDate = day).copy(endTime = LocalTime.of(9, 0))) }
    }

    @Test fun `todos reject a due time or repeat days without a due date`() = runBlocking {
        val dao = db.todoDao()
        assertRejected { dao.insert(todo(dueTime = LocalTime.of(8, 0))) }
        assertRejected { dao.insert(todo(repeatDaysMask = 127)) }
        assertRejected { dao.insert(todo(dueDate = day, repeatDaysMask = 0)) }
        assertRejected { dao.insert(todo(dueDate = day, repeatDaysMask = 128)) }
    }

    @Test fun `todos keep done_at in step with is_done`() = runBlocking {
        val dao = db.todoDao()
        assertRejected { dao.insert(todo(isDone = true, doneAt = null)) }
        assertRejected { dao.insert(todo(isDone = false, doneAt = 1L)) }
    }

    @Test fun `todos reject a bad update`() = runBlocking {
        val dao = db.todoDao()
        val id = dao.insert(todo())
        assertRejected { dao.update(todo(isDone = true, doneAt = null).copy(id = id)) }
    }

    // reminders

    @Test fun `a reminder belongs to exactly one habit or todo`() = runBlocking {
        val dao = db.reminderDao()
        val habitId = db.habitDao().insert(habit())
        val todoId = db.todoDao().insert(todo())
        dao.insert(reminder(habitId = habitId))
        dao.insert(reminder(todoId = todoId))
        assertRejected { dao.insert(reminder()) }
        assertRejected { dao.insert(reminder(habitId = habitId, todoId = todoId)) }
    }

    @Test fun `reminders reject a bad update`() = runBlocking {
        val dao = db.reminderDao()
        val habitId = db.habitDao().insert(habit())
        val id = dao.insert(reminder(habitId = habitId)).toInt()
        assertRejected { dao.update(reminder().copy(id = id)) }
    }

    private suspend fun assertRejected(write: suspend () -> Any) {
        try {
            write()
            fail("expected the CHECK trigger to reject this row")
        } catch (e: SQLiteException) {
            // RAISE(ABORT) from a trigger
        }
    }

    private fun habit(name: String = "Read", daysMask: Int = 127, targetCount: Int = 1) = HabitEntity(
        name = name, color = "#FF8A3D", daysMask = daysMask, startDate = day,
        targetCount = targetCount, createdAt = 0, updatedAt = 0,
    )

    private fun log(habitId: Long, date: LocalDate, status: Int, count: Int) = HabitLogEntity(
        habitId = habitId, logDate = date, status = status, count = count, loggedAt = 0,
    )

    private fun schedule(habitId: Long, from: LocalDate, daysMask: Int = 127, targetCount: Int = 1) =
        HabitScheduleEntity(habitId = habitId, effectiveFrom = from, daysMask = daysMask, targetCount = targetCount, createdAt = 0)

    private fun todo(
        title: String = "Pay rent",
        priority: Int = TodoEntity.PRIORITY_MEDIUM,
        dueDate: LocalDate? = null,
        dueTime: LocalTime? = null,
        repeatDaysMask: Int? = null,
        isDone: Boolean = false,
        doneAt: Long? = null,
    ) = TodoEntity(
        title = title, titleSearch = title.lowercase(), priority = priority, dueDate = dueDate,
        dueTime = dueTime, repeatDaysMask = repeatDaysMask, isDone = isDone, doneAt = doneAt,
        createdAt = 0, updatedAt = 0,
    )

    private fun reminder(habitId: Long? = null, todoId: Long? = null) = ReminderEntity(
        habitId = habitId, todoId = todoId, remindTime = LocalTime.of(7, 0), createdAt = 0,
    )
}
