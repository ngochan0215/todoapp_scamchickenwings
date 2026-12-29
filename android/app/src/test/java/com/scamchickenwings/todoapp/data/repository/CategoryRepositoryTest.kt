package com.scamchickenwings.todoapp.data.repository

import androidx.room.Room
import com.scamchickenwings.todoapp.data.calendar.FakeCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.domain.model.CategoryError
import com.scamchickenwings.todoapp.domain.model.CategoryRuleException
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.reminder.FakeReminders
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CategoryRepositoryTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val clock = Clock.fixed(Instant.parse("2026-12-14T02:00:00Z"), ZoneOffset.ofHours(7))

    private lateinit var db: AppDatabase
    private lateinit var categories: CategoryRepository
    private lateinit var todos: TodoRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .addCallback(CheckConstraints)
            .build()
        categories = CategoryRepository(db, clock)
        todos = TodoRepository(db, clock, FakeReminders(db, clock).repository, FakeCalendarSyncScheduler())
    }

    @After fun tearDown() = db.close()

    private suspend fun assertRejected(error: CategoryError, block: suspend () -> Unit) {
        try {
            block()
            fail("expected CategoryRuleException")
        } catch (e: CategoryRuleException) {
            assertEquals(error, e.error)
        }
    }

    @Test fun `a name is trimmed, and used once whatever its case`() = runBlocking {
        val trip = categories.create("  Đi Phú Quốc ", "star")
        categories.create("Work", "clock")
        assertEquals(listOf("Đi Phú Quốc", "Work"), categories.observeCategories().first().map { it.name })

        assertRejected(CategoryError.NAME_EMPTY) { categories.create("  ", "star") }
        assertRejected(CategoryError.NAME_TOO_LONG) { categories.create("x".repeat(51), "star") }
        assertRejected(CategoryError.NAME_TAKEN) { categories.create("đi phú quốc", "star") }
        assertRejected(CategoryError.NAME_TAKEN) { categories.update(trip, "WORK", "star") }
        assertRejected(CategoryError.NOT_FOUND) { categories.update(99, "Study", "star") }
        // Changing only the case or the icon of its own name is fine.
        categories.update(trip, "đi Phú Quốc", "moon")
        assertEquals("moon", categories.observeCategory(trip).first()!!.icon)
    }

    @Test fun `progress counts done todos of all in the category`() = runBlocking {
        val trip = categories.create("Trip", "star")
        val empty = categories.create("Work", "star")
        val first = todos.create(TodoDraft(title = "Book a room", categoryId = trip))
        todos.create(TodoDraft(title = "Pack", categoryId = trip))
        todos.create(TodoDraft(title = "Elsewhere"))
        todos.setDone(first, true)

        val progress = categories.observeCategories().first().associate { it.id to (it.done to it.total) }
        assertEquals(mapOf(trip to (1 to 2), empty to (0 to 0)), progress)
        assertEquals(setOf("Book a room", "Pack"), todos.observeInCategory(trip).first().map { it.title }.toSet())
    }

    @Test fun `deleting a category keeps its todos`() = runBlocking {
        val trip = categories.create("Trip", "star")
        val id = todos.create(TodoDraft(title = "Pack", categoryId = trip))
        categories.delete(trip)
        assertNull(todos.observeTodo(id).first()!!.categoryId)
        assertNull(categories.observeCategory(trip).first())
        // A form opened before that still saves.
        todos.update(id, TodoDraft(title = "Pack bags", categoryId = trip))
        assertNull(todos.observeTodo(id).first()!!.categoryId)
    }

    @Test fun `the next repeat stays in the category`() = runBlocking {
        val home = categories.create("Home", "house")
        val id = todos.create(TodoDraft(title = "Clean", dueDate = monday, repeatDaysMask = 127, categoryId = home))
        todos.setDone(id, true)
        assertEquals(monday.plusDays(1), todos.observeInCategory(home).first().single { !it.isDone }.dueDate)
    }
}
