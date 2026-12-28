package com.scamchickenwings.todoapp.ui.todo.edit

import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Todo
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoFormTest {
    private val day = LocalDate.of(2026, 12, 17)
    private val five = LocalTime.of(17, 0)

    @Test fun `removing the date removes the time`() {
        val form = TodoForm(title = "Report", dueDate = day, dueTime = five)
        assertNull(form.withDate(null).dueTime)
        assertEquals(five, form.withDate(day.plusDays(1)).dueTime)
    }

    @Test fun `an edit keeps what the form has no field for`() {
        val todo = Todo(
            id = 7, title = "Report", description = null, priority = TodoPriority.HIGH,
            dueDate = day, dueTime = five, repeatDaysMask = null, isDone = false, doneAt = null,
        )
        val draft = TodoForm.from(todo).toDraft()
        assertEquals(TodoPriority.HIGH, draft.priority)
        assertEquals("", draft.description)
        assertEquals(day, draft.dueDate)
        assertEquals(five, draft.dueTime)
    }

    @Test fun `each error goes to its field`() {
        val errors = setOf(TodoError.TITLE_EMPTY, TodoError.TIME_WITHOUT_DATE, TodoError.NOT_FOUND).byField()
        assertEquals(mapOf(TodoFormField.Title to TodoError.TITLE_EMPTY, TodoFormField.Time to TodoError.TIME_WITHOUT_DATE), errors)
    }

    @Test fun `a blank title is the only error of an empty form`() {
        assertEquals(setOf(TodoError.TITLE_EMPTY), TodoForm().toDraft().validate(day.atTime(9, 0)))
    }

    @Test fun `a past deadline is refused unless it is the saved one`() {
        val now = day.atTime(9, 0)
        val yesterday = day.minusDays(1)
        val draft = TodoForm(title = "Report", dueDate = yesterday).toDraft()
        assertEquals(setOf(TodoError.DATE_IN_PAST), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.validate(now, savedDate = yesterday))
        assertEquals(setOf(TodoError.DATE_IN_PAST), draft.validate(now, savedDate = yesterday.minusDays(1)))
        assertEquals(emptySet<TodoError>(), draft.copy(dueDate = day).validate(now))
    }

    @Test fun `an earlier time today is refused unless it is the saved one`() {
        val now = day.atTime(9, 0, 40)
        val draft = TodoForm(title = "Report", dueDate = day, dueTime = LocalTime.of(8, 59)).toDraft()
        assertEquals(setOf(TodoError.TIME_IN_PAST), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.validate(now, savedDate = day, savedTime = LocalTime.of(8, 59)))
        // This minute still counts, and so does an earlier time on a later day.
        assertEquals(emptySet<TodoError>(), draft.copy(dueTime = LocalTime.of(9, 0)).validate(now))
        assertEquals(emptySet<TodoError>(), draft.copy(dueDate = day.plusDays(1)).validate(now))
    }

    // D02, D05

    @Test fun `a new reminder is an hour before the deadline while that is ahead`() {
        val eight = LocalTime.of(8, 0)
        val form = TodoForm(title = "Report", dueDate = day, dueTime = five)
        fun suggest(form: TodoForm, now: LocalDateTime) = form.withReminderOn(true, now, eight, null).reminder?.at
        assertEquals(day.atTime(16, 0), suggest(form, day.atTime(9, 0)))
        assertEquals(day.atTime(17, 0), suggest(form, day.atTime(16, 30)))
        assertEquals(day.atTime(8, 0), suggest(form.copy(dueTime = null), day.minusDays(1).atTime(9, 0)))
        assertEquals(day.atTime(10, 0), suggest(form.copy(dueTime = null), day.atTime(9, 10)))
        assertEquals(day.atTime(23, 59), suggest(form.copy(dueTime = null), day.atTime(23, 10)))
        assertEquals(day.plusDays(1).atTime(8, 0), suggest(TodoForm(title = "Report"), day.atTime(9, 0)))
    }

    @Test fun `switching the reminder off and on keeps its time, unless it has passed`() {
        val saved = TodoReminder(day.atTime(12, 0))
        val form = TodoForm(title = "Report", dueDate = day, dueTime = five, reminder = saved)
        val off = form.withReminderOn(false, day.atTime(9, 0), five, saved)
        assertEquals(saved.copy(enabled = false), off.reminder)
        assertEquals(saved, off.withReminderOn(true, day.atTime(9, 0), five, saved).reminder)
        assertEquals(day.atTime(16, 0), off.withReminderOn(true, day.atTime(12, 0), five, saved).reminder?.at)
    }

    @Test fun `a new todo with the reminder switched off again has none`() {
        val form = TodoForm(title = "Report")
        val now = day.atTime(9, 0)
        assertEquals(form, form.withReminderOn(true, now, five, null).withReminderOn(false, now, five, null))
    }

    @Test fun `a reminder must be ahead and not after the deadline`() {
        val now = day.atTime(9, 0)
        val form = TodoForm(title = "Report", dueDate = day, dueTime = five)
        fun errors(at: LocalDateTime, saved: TodoReminder? = null) =
            form.copy(reminder = TodoReminder(at)).toDraft().validate(now, savedReminder = saved)
        assertEquals(setOf(TodoError.REMINDER_IN_PAST), errors(now))
        assertEquals(emptySet<TodoError>(), errors(now, saved = TodoReminder(now)))
        assertEquals(emptySet<TodoError>(), errors(day.atTime(17, 0)))
        assertEquals(setOf(TodoError.REMINDER_AFTER_DEADLINE), errors(day.atTime(17, 1)))
        val off = form.copy(reminder = TodoReminder(day.minusDays(3).atTime(9, 0), enabled = false))
        assertEquals("one that is off is not checked", emptySet<TodoError>(), off.toDraft().validate(now))
    }

    @Test fun `removing the date or the time removes the end`() {
        val form = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = five.plusHours(1))
        assertNull(form.withDate(null).endTime)
        assertNull(form.withTime(null).endTime)
        assertEquals(five.plusHours(1), form.withDate(day.plusDays(1)).endTime)
    }

    @Test fun `moving the start keeps the length, unless it would pass midnight`() {
        val form = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = LocalTime.of(18, 30))
        assertEquals(LocalTime.of(10, 30), form.withTime(LocalTime.of(9, 0)).endTime)
        assertEquals(LocalTime.of(18, 30), form.withTime(LocalTime.of(23, 0)).endTime)
        assertNull(form.copy(endTime = null).withTime(LocalTime.of(9, 0)).endTime)
    }

    @Test fun `the end picker opens an hour after the start, on the same day`() {
        val form = TodoForm(dueDate = day, dueTime = five)
        assertEquals(LocalTime.of(18, 0), form.suggestedEnd())
        assertEquals(LocalTime.of(23, 59), form.copy(dueTime = LocalTime.of(23, 0)).suggestedEnd())
        assertEquals(LocalTime.of(17, 20), form.copy(endTime = LocalTime.of(17, 20)).suggestedEnd())
    }

    @Test fun `the end must come after the start`() {
        val now = day.atTime(9, 0)
        val draft = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = five).toDraft()
        assertEquals(setOf(TodoError.END_NOT_AFTER_START), draft.validate(now))
        assertEquals(emptySet<TodoError>(), draft.copy(endTime = five.plusMinutes(1)).validate(now))
        assertEquals(setOf(TodoError.END_WITHOUT_TIME), draft.copy(dueTime = null).validate(now))
        assertEquals(mapOf(TodoFormField.EndTime to TodoError.END_NOT_AFTER_START), draft.validate(now).byField())
    }

    @Test fun `something under way can be added, something that ended cannot`() {
        val draft = TodoForm(title = "Lesson", dueDate = day, dueTime = five, endTime = LocalTime.of(18, 0)).toDraft()
        assertEquals(emptySet<TodoError>(), draft.validate(day.atTime(17, 30)))
        val evening = day.atTime(18, 1)
        assertEquals(setOf(TodoError.TIME_IN_PAST), draft.validate(evening))
        assertEquals(emptySet<TodoError>(), draft.validate(evening, savedDate = day, savedTime = five, savedEnd = LocalTime.of(18, 0)))
    }

    // B13. The 17th is a Thursday.

    @Test fun `choosing a repeat day sets the first deadline when there is none`() {
        val form = TodoForm(title = "Water plants").toggleRepeatDay(DayOfWeek.MONDAY, day)
        assertEquals(LocalDate.of(2026, 12, 21), form.dueDate)
        assertEquals(DaysMask.of(setOf(DayOfWeek.MONDAY)), form.toDraft().repeatDaysMask)
        assertEquals(day, TodoForm().toggleRepeatDay(DayOfWeek.THURSDAY, day).dueDate)
        val dated = TodoForm(dueDate = day.plusDays(1)).toggleRepeatDay(DayOfWeek.MONDAY, day)
        assertEquals("a chosen deadline stays", day.plusDays(1), dated.dueDate)
    }

    @Test fun `no repeat day, or no date, means it does not repeat`() {
        val form = TodoForm(title = "Water plants").toggleRepeatDay(DayOfWeek.MONDAY, day)
        assertNull(form.toggleRepeatDay(DayOfWeek.MONDAY, day).toDraft().repeatDaysMask)
        assertNull(form.withDate(null).toDraft().repeatDaysMask)
        val broken = form.toDraft().copy(dueDate = null).validate(day.atTime(9, 0))
        assertEquals(setOf(TodoError.REPEAT_WITHOUT_DATE), broken)
    }
}
