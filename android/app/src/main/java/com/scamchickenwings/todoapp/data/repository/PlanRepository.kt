package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.plan.PlanApi
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.AddedPlan
import com.scamchickenwings.todoapp.domain.model.Plan
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The AI planner (H). [draft] only asks; [add] is the one place where a plan becomes real, through the
 * same repositories as items added by hand, so the same rules apply.
 */
@Singleton
class PlanRepository @Inject constructor(
    private val db: AppDatabase,
    private val api: PlanApi,
    private val store: SettingsDataStore,
    private val categories: CategoryRepository,
    private val todos: TodoRepository,
    private val habits: HabitRepository,
    private val languages: LanguageRepository,
    private val today: TodayProvider,
    private val clock: Clock,
) {
    /** The user has read that goals are sent to an AI service. */
    val noticeAccepted: Flow<Boolean> = store.planNoticeAccepted

    suspend fun acceptNotice() = store.setPlanNoticeAccepted()

    /** H01, H06. Changes nothing in the app. Throws PlanException when there is no draft. */
    suspend fun draft(goal: String): Plan =
        api.draft(goal.trim(), today.today(), clock.zone, languages.currentTag(), store.plannerDeviceId())

    /**
     * H03: adds the ticked items, all of them or none. A category that already has the name is used
     * again. A broken rule is thrown as by the repository it belongs to.
     */
    suspend fun add(plan: Plan): AddedPlan {
        val name = plan.categoryName.trim()
        val added = db.withTransaction {
            val wanted = name.isNotEmpty() && plan.keptTodos.isNotEmpty()
            val existing = if (wanted) categories.findByName(name) else null
            val categoryId = existing ?: if (wanted) categories.create(name, plan.categoryIcon) else null
            AddedPlan(
                categoryId = categoryId,
                categoryName = if (wanted) name else "",
                categoryIsNew = wanted && existing == null,
                todoIds = plan.keptTodos.map { todos.insert(it.toDraft(categoryId)) },
                habitIds = plan.keptHabits.map { habits.insert(it.toDraft(today.today())) },
            )
        }
        added.todoIds.forEach { todos.announce(it) }
        added.habitIds.forEach { habits.announce(it) }
        return added
    }

    /** Takes away everything [add] made. */
    suspend fun undo(added: AddedPlan) {
        added.todoIds.forEach { todos.delete(it) }
        added.habitIds.forEach { habits.delete(it) }
        if (added.categoryIsNew) added.categoryId?.let { categories.delete(it) }
    }
}
