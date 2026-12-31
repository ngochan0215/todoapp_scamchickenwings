package com.scamchickenwings.todoapp.ui.todo.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.core.util.QuickAdd
import com.scamchickenwings.todoapp.core.util.QuickAddResult
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.data.repository.ReminderRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.keepForm
import com.scamchickenwings.todoapp.ui.navigation.TodoEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodoEditState(
    val isNew: Boolean,
    /** When the form opened, refreshed on Save: deadlines before it are refused. */
    val now: LocalDateTime,
    val loading: Boolean,
    val form: TodoForm = TodoForm(),
    val initial: TodoForm = TodoForm(),
    /** Errors stay hidden until the first Save, then follow every change. */
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val notFound: Boolean = false,
    /** F12: the form could not be read; "Try again" does it afresh. */
    val loadFailed: Boolean = false,
    /** F12: the database did not take it. What was typed is still in the form. */
    val saveFailed: Boolean = false,
    /** D02: the time of day a new reminder starts with. */
    val defaultRemindTime: LocalTime = Settings.FALLBACK_REMIND_TIME,
    /** B15: what the category picker (P14) offers. */
    val categories: List<Category> = emptyList(),
    /** The first weekday of "Repeat on", from the week start setting. */
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    /** G05: the day and time found in the title, until they are used or the title changes. */
    val quickAdd: QuickAddResult? = null,
) {
    /** Where the date picker opens when there is no date yet, and how dates are written. */
    val today: LocalDate get() = now.toLocalDate()

    /** Null as well when the chosen one was deleted in the meantime. */
    val category: Category? get() = categories.firstOrNull { it.id == form.categoryId }

    val dirty: Boolean get() = form != initial

    val errors: Set<TodoError>
        get() = form.toDraft().validate(
            now,
            savedDate = initial.dueDate,
            savedTime = initial.dueTime,
            savedEnd = initial.endTime,
            savedReminder = initial.reminder,
        )

    val fieldErrors: Map<TodoFormField, TodoError> get() = if (showErrors) errors.byField() else emptyMap()
}

/** S11 for B01 (new todo) and B04 (edit), with the B07 deadline, the D02 reminder and F06 field errors. */
@HiltViewModel
class TodoEditViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TodoRepository,
    private val reminders: ReminderRepository,
    categories: CategoryRepository,
    settings: SettingsRepository,
    private val todayProvider: TodayProvider,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<TodoEditRoute>()
    private val todoId: Long? = route.todoId

    /** A new todo added from a category's screen starts in it. */
    private val emptyForm = TodoForm(categoryId = route.categoryId)

    /** What was typed before Android stopped the app in the background. */
    private val kept: TodoForm? =
        savedStateHandle.keepForm(TodoForm::class.java) { state.value.let { if (it.dirty) it.form else null } }

    private val _state = MutableStateFlow(
        TodoEditState(
            isNew = todoId == null,
            now = todayProvider.now(),
            loading = todoId != null,
            form = kept ?: emptyForm,
            initial = emptyForm,
            quickAdd = kept?.title?.let(::readTitle),
        ),
    )
    val state: StateFlow<TodoEditState> = _state.asStateFlow()

    init {
        if (todoId != null) load(todoId)
        viewModelScope.launch {
            val saved = settings.settings.first()
            _state.update { it.copy(defaultRemindTime = saved.remindTimeOrDefault, weekStart = saved.weekStartDay) }
        }
    }

    init {
        viewModelScope.launch {
            // Without the list the form still works; only the picker is empty.
            categories.observeCategories().catch { emit(emptyList()) }.collect { list ->
                _state.update { it.copy(categories = list) }
            }
        }
    }

    private fun load(id: Long) {
        viewModelScope.launch {
            val read = dataCall(failed = false) {
                val todo = repository.observeTodo(id).first()
                if (todo == null) {
                    _state.update { it.copy(loading = false, notFound = true) }
                    return@dataCall true
                }
                val form = TodoForm.from(todo, reminders.observeForTodo(id).first())
                _state.update { it.copy(loading = false, form = kept ?: form, initial = form) }
                true
            }
            if (!read) _state.update { it.copy(loadFailed = true) }
        }
    }

    fun retry() {
        _state.update { it.copy(loadFailed = false) }
        if (todoId != null) load(todoId)
    }

    fun setTitle(value: String) = _state.update { it.copy(form = it.form.copy(title = value), quickAdd = readTitle(value)) }

    /** G05: what the title says about the deadline; only for a new todo, as an old one has its own. */
    private fun readTitle(title: String): QuickAddResult? =
        if (todoId == null) QuickAdd.parse(title, todayProvider.now()) else null

    /** G05: puts the day and time in their fields and leaves the rest as the title. */
    fun useQuickAdd() = _state.update { state ->
        state.quickAdd?.let { state.copy(form = state.form.withQuickAdd(it), quickAdd = null) } ?: state
    }

    fun setDescription(value: String) = edit { copy(description = value) }
    fun setDate(value: LocalDate?) = edit { withDate(value) }
    fun setTime(value: LocalTime?) = edit { withTime(value) }
    fun setPriority(value: TodoPriority) = edit { copy(priority = value) }
    fun toggleRepeatDay(day: DayOfWeek) = edit { toggleRepeatDay(day, todayProvider.today()) }
    fun setCategory(id: Long?) = edit { copy(categoryId = id) }
    fun setEndTime(value: LocalTime?) = edit { copy(endTime = value) }

    fun setReminderOn(value: Boolean) {
        _state.update {
            // The form may have been open for a while.
            val now = todayProvider.now()
            it.copy(now = now, form = it.form.withReminderOn(value, now, it.defaultRemindTime, it.initial.reminder))
        }
    }

    fun setReminderAt(value: LocalDateTime) = edit { withReminderAt(value) }

    private fun edit(change: TodoForm.() -> TodoForm) {
        _state.update { it.copy(form = it.form.change()) }
    }

    fun save() {
        if (_state.value.let { it.saving || it.loading }) return
        _state.update { it.copy(now = todayProvider.now()) }
        val current = _state.value
        if (current.errors.isNotEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true, showErrors = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                val draft = current.form.toDraft()
                val saved = dataCall(failed = false) {
                    if (todoId == null) repository.create(draft) else repository.update(todoId, draft)
                    true
                }
                _state.update { it.copy(saving = false, saved = saved, saveFailed = !saved) }
            } catch (e: TodoRuleException) {
                // The form checks the same rules first, so only a todo deleted meanwhile, or a time
                // that passed in the moment between, gets here. The new time makes the form show that error.
                _state.update {
                    it.copy(now = todayProvider.now(), saving = false, showErrors = true, notFound = TodoError.NOT_FOUND in e.errors)
                }
            }
        }
    }
}
