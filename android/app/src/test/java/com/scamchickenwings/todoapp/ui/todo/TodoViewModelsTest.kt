package com.scamchickenwings.todoapp.ui.todo

import androidx.lifecycle.SavedStateHandle
import com.scamchickenwings.todoapp.domain.model.CategoryError
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.ui.category.CategoryDetailState
import com.scamchickenwings.todoapp.ui.category.CategoryDetailViewModel
import com.scamchickenwings.todoapp.ui.category.CategoryEditState
import com.scamchickenwings.todoapp.ui.category.CategoryEditViewModel
import com.scamchickenwings.todoapp.ui.category.CategoryListState
import com.scamchickenwings.todoapp.ui.category.CategoryListViewModel
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.todo.detail.TodoDetailEvent
import com.scamchickenwings.todoapp.ui.todo.detail.TodoDetailState
import com.scamchickenwings.todoapp.ui.todo.detail.TodoDetailViewModel
import com.scamchickenwings.todoapp.ui.todo.edit.TodoEditViewModel
import com.scamchickenwings.todoapp.ui.todo.edit.TodoFormField
import com.scamchickenwings.todoapp.ui.todo.list.TodoFilter
import com.scamchickenwings.todoapp.ui.todo.list.TodoListEvent
import com.scamchickenwings.todoapp.ui.todo.list.TodoListState
import com.scamchickenwings.todoapp.ui.todo.list.TodoListViewModel
import com.scamchickenwings.todoapp.ui.todo.list.TodoSort
import com.scamchickenwings.todoapp.ui.todo.list.TodoStatus
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** S04, S10, S11, S15 and one category's screen from tap to database and back. */
class TodoViewModelsTest : ViewModelTest() {
    private fun add(title: String, build: TodoDraft.() -> TodoDraft = { this }): Long =
        await { todos.create(TodoDraft(title = title).build()) }

    private fun todo(id: Long) = await { todos.observeTodo(id).first() }
    private fun list() = TodoListViewModel(todos, settings, clock, ticker)
    private fun detail(id: Long) = TodoDetailViewModel(args("todoId" to id), todos, reminders.repository, categories, clock, ticker)
    private fun edit(id: Long? = null, category: Long? = null) = edit(args("todoId" to id, "categoryId" to category))
    private fun edit(handle: SavedStateHandle) =
        TodoEditViewModel(handle, todos, reminders.repository, categories, settings, today)

    private fun TodoListState.Loaded.titles() = sections.flatMap { section -> section.items.map { it.todo.title } }

    // S04

    @Test fun `filters, sorting and the minute a todo becomes overdue`() {
        add("At ten") { copy(dueDate = monday, dueTime = LocalTime.of(10, 0), priority = TodoPriority.LOW) }
        add("Tomorrow") { copy(dueDate = monday.plusDays(1), priority = TodoPriority.HIGH) }
        add("Some day")
        val vm = list()
        val state = vm.state.watch()
        assertEquals(listOf("At ten", "Tomorrow", "Some day"), state.loaded<TodoListState.Loaded>().titles())
        vm.sortBy(TodoSort.Priority)
        assertEquals(
            listOf("Tomorrow", "Some day", "At ten"),
            state.loaded<TodoListState.Loaded> { it.sort == TodoSort.Priority }.titles(),
        )
        vm.selectFilter(TodoFilter.Today)
        assertEquals(listOf("At ten"), state.loaded<TodoListState.Loaded> { it.filter == TodoFilter.Today }.titles())
        vm.selectFilter(TodoFilter.Overdue)
        assertTrue(state.loaded<TodoListState.Loaded> { it.filter == TodoFilter.Overdue }.titles().isEmpty())
        moveTo(monday.atTime(10, 1))
        assertEquals(listOf("At ten"), state.loaded<TodoListState.Loaded> { it.sections.isNotEmpty() }.titles())
    }

    @Test fun `the box finishes, Undo and a second tap reopen, a deleted one fails`() {
        val id = add("Gym") { copy(dueDate = monday, repeatDaysMask = 1) }
        val vm = list()
        val state = vm.state.watch()
        val events = vm.events.record()
        fun item() = state.loaded<TodoListState.Loaded>().sections.first().items.single { it.todo.id == id }
        vm.toggleDone(item())
        assertEquals(TodoListEvent.Done(id, "Gym", monday.plusDays(7)), events.next())
        assertEquals(2, state.loaded<TodoListState.Loaded> { it.titles().size == 2 }.sections.size)
        vm.undoDone(id)
        state.loaded<TodoListState.Loaded> { it.titles().size == 1 }
        assertFalse(todo(id)!!.isDone)
        vm.toggleDone(item())
        events.next()
        state.loaded<TodoListState.Loaded> { it.titles().size == 2 }
        val done = item()
        vm.toggleDone(done)
        assertEquals(TodoListEvent.Reopened, events.next())
        await { todos.delete(id) }
        vm.toggleDone(done)
        assertEquals(TodoListEvent.Failed, events.next())
    }

    @Test fun `search looks through the open todos, those done before, and the chosen filter`() {
        add("Nộp báo cáo") { copy(dueDate = monday) }
        val old = add("Báo cáo cũ")
        await { todos.setDone(old, true) }
        moveTo(monday.plusDays(2).atTime(9, 0))
        add("Mua sữa")
        val vm = list()
        val state = vm.state.watch()
        assertNull(vm.query.value)
        vm.search("  bao cao ")
        val found = state.loaded<TodoListState.Loaded> { it.query == "bao cao" }
        assertEquals(listOf("Nộp báo cáo", "Báo cáo cũ"), found.titles())
        assertEquals(TodoStatus.OVERDUE, found.sections.first().items.single().status)
        vm.selectFilter(TodoFilter.Done)
        assertEquals(listOf("Báo cáo cũ"), state.loaded<TodoListState.Loaded> { it.filter == TodoFilter.Done }.titles())
        vm.selectFilter(TodoFilter.Today)
        assertTrue(state.loaded<TodoListState.Loaded> { it.filter == TodoFilter.Today }.titles().isEmpty())
        vm.selectFilter(TodoFilter.All)
        vm.search("%")
        assertTrue(state.loaded<TodoListState.Loaded> { it.query == "%" }.titles().isEmpty())
        vm.search(null)
        assertEquals(2, state.loaded<TodoListState.Loaded> { it.query.isEmpty() }.titles().size)
    }

    @Test fun `the done history loads by month and jumps to a day`() {
        val november = monday.minusMonths(1)
        moveTo(november.atTime(9, 0))
        val old = add("Old")
        await { todos.setDone(old, true) }
        moveTo(monday.atTime(9, 0))
        val new = add("New")
        await { todos.setDone(new, true) }

        val vm = list()
        val state = vm.state.watch()
        val picker = vm.dayPicker.watch()
        vm.openDayPicker() // nothing is loaded yet
        state.loaded<TodoListState.Loaded>()
        assertNull(vm.dayPicker.value)
        vm.selectFilter(TodoFilter.Done)
        assertTrue(state.loaded<TodoListState.Loaded> { it.filter == TodoFilter.Done && it.titles() == listOf("New") }.canLoadEarlier)
        vm.loadEarlier()
        assertFalse(state.loaded<TodoListState.Loaded> { it.titles() == listOf("New", "Old") }.canLoadEarlier)

        vm.openDayPicker()
        val month = picker.await { it != null }!!
        assertEquals(YearMonth.of(2026, 12), month.month)
        assertTrue(month.canGoBack)
        assertFalse(month.canGoForward)
        assertEquals(listOf(monday), month.weeks.flatten().filterNotNull().filter { it.hasDone }.map { it.date })
        vm.previousMonth()
        val before = picker.await { it?.month == YearMonth.of(2026, 11) }!!
        assertFalse(before.canGoBack)
        assertTrue(before.canGoForward)
        vm.nextMonth()
        picker.await { it?.month == YearMonth.of(2026, 12) }
        vm.jumpTo(november)
        assertEquals(listOf("Old"), state.loaded<TodoListState.Loaded> { it.jumpedTo == november }.titles())
        picker.await { it == null }
        vm.openDayPicker()
        picker.await { it?.month == YearMonth.of(2026, 11) }
        vm.closeDayPicker()
        picker.await { it == null }
        vm.backToLatest()
        assertNull(state.loaded<TodoListState.Loaded> { it.jumpedTo == null && it.sections.isNotEmpty() }.jumpedTo)
    }

    @Test fun `a broken database shows Failed, closes the calendar, and both open again after the repair`() {
        add("A")
        val vm = list()
        val state = vm.state.watch()
        val picker = vm.dayPicker.watch()
        val item = state.loaded<TodoListState.Loaded>().sections.single().items.single()
        breakTable("todos")
        vm.openDayPicker()
        vm.toggleDone(item)
        assertEquals(TodoListEvent.Failed, vm.events.record().next())
        vm.selectFilter(TodoFilter.Done)
        state.loaded<TodoListState.Failed>()
        assertNull(vm.dayPicker.value)
        repair("todos")
        vm.retry()
        state.loaded<TodoListState.Loaded>()
        vm.openDayPicker()
        picker.await { it != null }
    }

    // S10

    @Test fun `the detail screen follows done, overdue, the reminder and the category`() {
        val work = await { categories.create("Work", "star") }
        val id = add("Report") {
            copy(
                dueDate = monday, dueTime = LocalTime.of(12, 0), categoryId = work, repeatDaysMask = 2,
                reminder = TodoReminder(monday.atTime(11, 0)),
            )
        }
        val vm = detail(id)
        val state = vm.state.watch()
        val events = vm.events.record()
        val open = state.loaded<TodoDetailState.Loaded>()
        assertEquals("Work", open.category?.name)
        assertEquals(monday.atTime(11, 0), open.remindAt)
        assertFalse(open.overdue)
        moveTo(monday.atTime(12, 1))
        state.loaded<TodoDetailState.Loaded> { it.overdue }
        vm.setDone(true)
        assertEquals(TodoDetailEvent.NextAdded(monday.plusDays(1)), events.next())
        assertEquals(monday.atTime(12, 1), state.loaded<TodoDetailState.Loaded> { it.doneAt != null }.doneAt)
        vm.setDone(false)
        state.loaded<TodoDetailState.Loaded> { it.doneAt == null && it.overdue }
        vm.delete()
        state.loaded<TodoDetailState.Gone>()
        vm.setDone(true)
        assertEquals(TodoDetailEvent.Failed, events.next())
    }

    @Test fun `the detail screen recovers from a broken database`() {
        val id = add("A")
        breakTable("todos")
        val vm = detail(id)
        val state = vm.state.watch()
        state.loaded<TodoDetailState.Failed>()
        vm.delete()
        assertEquals(TodoDetailEvent.Failed, vm.events.record().next())
        repair("todos")
        vm.retry()
        assertNull(state.loaded<TodoDetailState.Loaded>().category)
    }

    // S11

    @Test fun `a new todo keeps every field`() {
        val work = await { categories.create("Work", "star") }
        await { settings.setDefaultRemindTime(LocalTime.of(7, 0)); settings.setWeekStartDay(DayOfWeek.SUNDAY) }
        val vm = edit(category = work)
        val state = vm.state.watch()
        state.await { it.weekStart == DayOfWeek.SUNDAY && it.categories.size == 1 }
        assertEquals("Work", vm.state.value.category?.name)
        assertFalse(vm.state.value.dirty)
        vm.save()
        assertEquals(mapOf(TodoFormField.Title to TodoError.TITLE_EMPTY), state.await { it.showErrors }.fieldErrors)
        vm.setTitle("Plan")
        vm.setDescription("trip")
        vm.setPriority(TodoPriority.HIGH)
        vm.toggleRepeatDay(DayOfWeek.WEDNESDAY)
        assertEquals(monday.plusDays(2), vm.state.value.form.dueDate)
        vm.setDate(monday.plusDays(1))
        vm.setTime(LocalTime.of(14, 0))
        vm.setEndTime(LocalTime.of(13, 0))
        assertEquals(TodoError.END_NOT_AFTER_START, vm.state.value.fieldErrors[TodoFormField.EndTime])
        vm.setEndTime(LocalTime.of(15, 0))
        vm.setReminderOn(true)
        assertEquals(monday.plusDays(1).atTime(13, 0), vm.state.value.form.reminder?.at)
        vm.setReminderAt(monday.plusDays(1).atTime(12, 30))
        vm.setCategory(null)
        assertNull(vm.state.value.category)
        vm.save()
        vm.save()
        state.await { it.saved }
        val saved = await { todos.observeOpenAndDoneOn(monday).first() }.single()
        assertEquals("Plan", saved.title)
        assertEquals(TodoPriority.HIGH, saved.priority)
        assertEquals(LocalTime.of(15, 0), saved.endTime)
        assertEquals(4, saved.repeatDaysMask)
        assertNull(saved.categoryId)
        assertEquals(TodoReminder(monday.plusDays(1).atTime(12, 30)), await { reminders.repository.observeForTodo(saved.id).first() })
    }

    @Test fun `a form comes back as typed after Android stopped the app`() {
        val new = args("todoId" to null, "categoryId" to null)
        val typed = edit(new)
        typed.setTitle("Plan")
        typed.setDate(monday.plusDays(1))
        typed.setTime(LocalTime.of(14, 0))
        typed.setReminderOn(true)
        val restored = edit(new.afterProcessDeath())
        assertEquals(typed.state.value.form, restored.state.value.form)
        assertTrue(restored.state.value.dirty)

        val saved = args("todoId" to add("Old"), "categoryId" to null)
        val editing = edit(saved)
        editing.state.watch().await { !it.loading }
        editing.setTitle("New")
        val back = edit(saved.afterProcessDeath()).state.watch().await { !it.loading }
        assertEquals("New" to "Old", back.form.title to back.initial.title)

        val untouched = args("todoId" to null, "categoryId" to null)
        edit(untouched)
        assertFalse(edit(untouched.afterProcessDeath()).state.value.dirty)
    }

    @Test fun `a deadline that passed while the form was open is refused`() {
        val vm = edit()
        val state = vm.state.watch()
        vm.setTitle("Call")
        vm.setDate(monday)
        vm.setTime(LocalTime.of(9, 5))
        moveTo(monday.atTime(9, 6))
        vm.save()
        assertEquals(mapOf(TodoFormField.Time to TodoError.TIME_IN_PAST), state.await { it.showErrors }.fieldErrors)
        assertFalse(vm.state.value.saved)
    }

    @Test fun `an overdue todo can still be renamed, a deleted one closes the form`() {
        val id = add("Old") { copy(dueDate = monday) }
        moveTo(monday.plusDays(3).atTime(9, 0))
        val vm = edit(id)
        val state = vm.state.watch()
        state.await { !it.loading }
        vm.setTitle("Older")
        assertTrue(vm.state.value.dirty)
        vm.save()
        state.await { it.saved }
        assertEquals("Older", todo(id)?.title)

        val second = edit(id)
        val secondState = second.state.watch()
        secondState.await { !it.loading }
        await { todos.delete(id) }
        second.save()
        secondState.await { it.notFound }
        assertTrue(edit(id).state.watch().await { !it.loading }.notFound)
    }

    @Test fun `a form that cannot be read or saved keeps what was typed`() {
        val id = add("A")
        breakTable("todos")
        val vm = edit(id)
        val state = vm.state.watch()
        state.await { it.loadFailed }
        vm.save()
        assertFalse(vm.state.value.saving)
        repair("todos")
        vm.retry()
        state.await { !it.loading }
        vm.setTitle("Kept")
        breakTable("todos")
        vm.save()
        assertEquals("Kept", state.await { it.saveFailed }.form.title)
        repair("todos")
        vm.save()
        state.await { it.saved }
    }

    // S15 and one category

    @Test fun `a category is added, refused, renamed, filled, and deleted without its todos`() {
        val edit = CategoryEditViewModel(categories)
        val sheet = edit.state.watch()
        val list = CategoryListViewModel(categories).state.watch()
        assertTrue(list.loaded<CategoryListState.Loaded>().categories.isEmpty())
        edit.save(null, " Work ", HabitIcon.Moon)
        edit.reset() // still saving, so nothing is forgotten
        val id = sheet.loaded<CategoryEditState.Saved>().id
        edit.reset()
        assertEquals(CategoryEditState.Editing, edit.state.value)
        edit.save(null, "WORK", HabitIcon.Moon)
        assertEquals(CategoryEditState.Rejected(CategoryError.NAME_TAKEN), sheet.loaded<CategoryEditState.Rejected>())
        edit.save(id, "Work", HabitIcon.Default)
        sheet.loaded<CategoryEditState.Saved>()
        assertEquals("Work", list.loaded<CategoryListState.Loaded> { it.categories.size == 1 }.categories.single().name)

        val todo = add("In it") { copy(categoryId = id) }
        val vm = CategoryDetailViewModel(args("categoryId" to id), categories, todos, clock, ticker)
        val state = vm.state.watch()
        val events = vm.events.record()
        fun item() = state.loaded<CategoryDetailState.Loaded>().sections.single().items.single()
        vm.toggleDone(item())
        assertEquals(TodoListEvent.Done(todo, "In it", null), events.next())
        state.loaded<CategoryDetailState.Loaded> { it.category.done == 1 && it.sections.single().openCount == 0 }
        vm.toggleDone(item())
        assertEquals(TodoListEvent.Reopened, events.next())
        state.loaded<CategoryDetailState.Loaded> { it.sections.singleOrNull()?.openCount == 1 }
        val open = item()
        vm.toggleDone(open)
        events.next()
        vm.undoDone(todo)
        state.loaded<CategoryDetailState.Loaded> { it.sections.singleOrNull()?.openCount == 1 }
        vm.delete()
        state.loaded<CategoryDetailState.Gone>()
        assertNull(todo(todo)!!.categoryId)
        await { todos.delete(todo) }
        vm.toggleDone(open)
        assertEquals(TodoListEvent.Failed, events.next())
        edit.save(id, "Gone", HabitIcon.Moon)
        assertEquals(CategoryEditState.Rejected(CategoryError.NOT_FOUND), sheet.loaded<CategoryEditState.Rejected>())
    }

    @Test fun `categories recover from a broken database`() {
        val id = await { categories.create("Work", "star") }
        breakTable("categories")
        val listVm = CategoryListViewModel(categories)
        val list = listVm.state.watch()
        list.loaded<CategoryListState.Failed>()
        val vm = CategoryDetailViewModel(args("categoryId" to id), categories, todos, clock, ticker)
        val state = vm.state.watch()
        state.loaded<CategoryDetailState.Failed>()
        vm.delete()
        assertEquals(TodoListEvent.Failed, vm.events.record().next())
        val edit = CategoryEditViewModel(categories)
        edit.save(id, "Home", HabitIcon.Moon)
        edit.save(id, "Home", HabitIcon.Moon)
        edit.state.watch().loaded<CategoryEditState.Failed>()
        repair("categories")
        listVm.retry()
        vm.retry()
        list.loaded<CategoryListState.Loaded>()
        state.loaded<CategoryDetailState.Loaded>()
    }
}
