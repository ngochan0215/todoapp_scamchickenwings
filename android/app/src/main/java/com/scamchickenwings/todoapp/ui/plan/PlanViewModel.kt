package com.scamchickenwings.todoapp.ui.plan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.repository.PlanRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.AddedPlan
import com.scamchickenwings.todoapp.domain.model.CategoryRuleException
import com.scamchickenwings.todoapp.domain.model.HabitError
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.Plan
import com.scamchickenwings.todoapp.domain.model.PlanException
import com.scamchickenwings.todoapp.domain.model.PlanProblem
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import com.scamchickenwings.todoapp.ui.dataCall
import com.scamchickenwings.todoapp.ui.keepForm
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlanState(
    val goal: String = "",
    /** Deadlines before it are refused; refreshed with every change and on Add. */
    val now: LocalDateTime,
    val drafting: Boolean = false,
    /** Why the last try gave no draft. */
    val problem: PlanProblem? = null,
    /** What the AI asked about a vague goal, in the user's language. */
    val question: String? = null,
    /** First use: say that the text goes to an AI service. */
    val askNotice: Boolean = false,
    /** The draft to review; null while there is none. */
    val plan: Plan? = null,
    val saving: Boolean = false,
    /** F12: the database did not take it; nothing was added. */
    val saveFailed: Boolean = false,
    /** Set once the plan is added. */
    val added: AddedPlan? = null,
    /** False once the user has opened what was added: Undo could then take their changes away too. */
    val canUndo: Boolean = true,
    val undone: Boolean = false,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
) {
    val canDraft: Boolean get() = goal.isNotBlank() && !drafting

    val canAdd: Boolean
        get() = plan != null && plan.keptCount > 0 && !saving && !hasErrors

    /** Something ticked breaks a rule, such as a day that has passed since the draft was made. */
    val hasErrors: Boolean
        get() = plan != null && (plan.keptTodos.any { errorOf(it) != null } || plan.keptHabits.any { errorOf(it) != null })

    fun errorOf(todo: PlannedTodo): TodoError? = todo.toDraft().validate(now).minOrNull()

    fun errorOf(habit: PlannedHabit): HabitError? = habit.toDraft(now.toLocalDate()).validate(now.toLocalDate()).minOrNull()
}

/** S16: a goal (H01, H06), the draft to review and change (H03), and what was added. */
@HiltViewModel
class PlanViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PlanRepository,
    private val today: TodayProvider,
    settings: SettingsRepository,
) : ViewModel() {
    /** What survives when Android stops the app in the background. */
    private data class Kept(val goal: String, val plan: Plan?, val added: AddedPlan?, val canUndo: Boolean) : Serializable

    private val kept: Kept? = savedStateHandle.keepForm(Kept::class.java) {
        state.value.let { Kept(it.goal, it.plan, it.added, it.canUndo) }
    }

    private val _state = MutableStateFlow(
        PlanState(
            goal = kept?.goal.orEmpty(),
            now = today.now(),
            plan = kept?.plan,
            added = kept?.added,
            canUndo = kept?.canUndo ?: true,
        ),
    )
    val state: StateFlow<PlanState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        viewModelScope.launch {
            val weekStart = settings.weekStartDay.first()
            _state.update { it.copy(weekStart = weekStart) }
        }
    }

    fun setGoal(goal: String) = _state.update { it.copy(goal = goal, problem = null, question = null) }

    fun draft() {
        if (!state.value.canDraft || request?.isActive == true) return
        request = viewModelScope.launch {
            if (repository.noticeAccepted.first()) ask() else _state.update { it.copy(askNotice = true) }
        }
    }

    fun acceptNotice() {
        if (!state.value.askNotice) return
        _state.update { it.copy(askNotice = false) }
        request = viewModelScope.launch {
            // Not saved: it is only asked again next time
            dataCall(Unit) { repository.acceptNotice() }
            ask()
        }
    }

    fun declineNotice() = _state.update { it.copy(askNotice = false) }

    private suspend fun ask() {
        _state.update { it.copy(drafting = true, problem = null, question = null, undone = false) }
        try {
            // Null: the settings file, which has the phone's id, could not be written
            val plan = dataCall(null) { repository.draft(state.value.goal) }
            _state.update {
                if (plan == null) it.copy(problem = PlanProblem.UNAVAILABLE)
                else it.copy(plan = plan, now = today.now(), saveFailed = false)
            }
        } catch (e: PlanException) {
            _state.update { it.copy(problem = e.problem, question = e.question) }
        } finally {
            _state.update { it.copy(drafting = false) }
        }
    }

    fun cancelDrafting() {
        request?.cancel()
    }

    /** Back to the goal, which stays. */
    fun discard() = _state.update { it.copy(plan = null, saveFailed = false, undone = false) }

    fun setCategory(name: String) = change { it.copy(categoryName = name) }

    fun setTodo(index: Int, todo: PlannedTodo) = change { it.copy(todos = it.todos.replaced(index, todo)) }

    fun setHabit(index: Int, habit: PlannedHabit) = change { it.copy(habits = it.habits.replaced(index, habit)) }

    private fun change(block: (Plan) -> Plan) = _state.update {
        if (it.saving) it else it.copy(plan = it.plan?.let(block), now = today.now(), saveFailed = false, undone = false)
    }

    private fun <T> List<T>.replaced(index: Int, item: T) = mapIndexed { i, old -> if (i == index) item else old }

    fun add() {
        _state.update { it.copy(now = today.now(), undone = false) }
        val plan = state.value.plan
        if (plan == null || !state.value.canAdd) return
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val added = try {
                dataCall(null) { repository.add(plan) }
            } catch (_: TodoRuleException) {
                null // The minute changed in the moment between; the items show it with the new time.
            } catch (_: HabitRuleException) {
                null
            } catch (_: CategoryRuleException) {
                null
            }
            _state.update {
                it.copy(saving = false, saveFailed = added == null, added = added, canUndo = true, now = today.now())
            }
        }
    }

    /** Takes back everything that was added and shows the draft again. */
    fun undo() {
        val state = state.value
        val added = state.added
        if (added == null || !state.canUndo || state.saving) return
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val done = dataCall(false) {
                repository.undo(added)
                true
            }
            _state.update {
                if (done) it.copy(saving = false, added = null, undone = true, now = today.now())
                else it.copy(saving = false, saveFailed = true)
            }
        }
    }

    fun opened() = _state.update { it.copy(canUndo = false) }
}
