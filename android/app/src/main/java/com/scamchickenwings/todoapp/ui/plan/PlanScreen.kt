package com.scamchickenwings.todoapp.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.AddedPlan
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.MAX_GOAL_LENGTH
import com.scamchickenwings.todoapp.domain.model.Plan
import com.scamchickenwings.todoapp.domain.model.PlanProblem
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.scamchickenwings.todoapp.ui.components.ActionBar
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.CloseTopBar
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.DeadlineTag
import com.scamchickenwings.todoapp.ui.components.DeadlineTone
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.FieldError
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.InfoDialog
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.PriorityTag
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.SectionHeader
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.TodoRowPlaceholder
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.habit.daysText
import com.scamchickenwings.todoapp.ui.habit.edit.message
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.todo.edit.message
import com.scamchickenwings.todoapp.ui.todo.formatDue
import java.time.LocalDate

class PlanActions(
    val close: () -> Unit,
    val goal: (String) -> Unit,
    val draft: () -> Unit,
    val cancelDrafting: () -> Unit,
    val acceptNotice: () -> Unit,
    val declineNotice: () -> Unit,
    val category: (String) -> Unit,
    val todo: (Int, PlannedTodo) -> Unit,
    val habit: (Int, PlannedHabit) -> Unit,
    val add: () -> Unit,
    val discard: () -> Unit,
    val undo: () -> Unit,
    val openCategory: (Long) -> Unit,
)

@Composable
fun PlanRoute(onClose: () -> Unit, onOpenCategory: (Long) -> Unit, viewModel: PlanViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlanScreen(
        state = state,
        actions = PlanActions(
            close = onClose,
            goal = viewModel::setGoal,
            draft = viewModel::draft,
            cancelDrafting = viewModel::cancelDrafting,
            acceptNotice = viewModel::acceptNotice,
            declineNotice = viewModel::declineNotice,
            category = viewModel::setCategory,
            todo = viewModel::setTodo,
            habit = viewModel::setHabit,
            add = viewModel::add,
            discard = viewModel::discard,
            undo = viewModel::undo,
            openCategory = {
                viewModel.opened()
                onOpenCategory(it)
            },
        ),
    )
}

/**
 * S16 Plan with AI. Not in Figma yet: the goal is a form like S11, the draft uses the cards and tags of
 * the todo rows, and the bar at the bottom is the one of the forms.
 */
@Composable
fun PlanScreen(state: PlanState, actions: PlanActions) {
    when {
        state.added != null -> AddedStep(state, state.added, actions)
        state.plan != null -> ReviewStep(state, state.plan, actions)
        else -> GoalStep(state, actions)
    }
}

@Composable
private fun PlanScaffold(
    title: String,
    onClose: () -> Unit,
    bar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { CloseTopBar(title = title, onClose = onClose) },
        bottomBar = bar,
        content = content,
    )
}

@Composable
private fun GoalStep(state: PlanState, actions: PlanActions) {
    // Back while drafting stops that first, and keeps the goal.
    BackHandler(enabled = state.drafting, onBack = actions.cancelDrafting)
    PlanScaffold(
        title = stringResource(R.string.plan_title),
        onClose = actions.close,
        bar = {
            ActionBar {
                if (state.drafting) {
                    SecondaryButton(stringResource(R.string.action_cancel), actions.cancelDrafting)
                } else {
                    PrimaryButton(stringResource(R.string.plan_draft), actions.draft, enabled = state.canDraft)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(top = Spacing.x8, bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            if (state.drafting) {
                Text(
                    stringResource(R.string.plan_drafting),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = TodoTheme.type.bodyDefault,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)) {
                    repeat(PLACEHOLDERS) { TodoRowPlaceholder() }
                }
            } else {
                state.problem?.let { ProblemBanner(it, state.question, actions.draft) }
                SupportText(stringResource(R.string.plan_intro))
                TodoTextField(
                    value = state.goal,
                    onValueChange = actions.goal,
                    label = stringResource(R.string.plan_goal),
                    maxLength = MAX_GOAL_LENGTH,
                    placeholder = stringResource(R.string.plan_goal_hint),
                    singleLine = false,
                )
                SupportText(stringResource(R.string.plan_privacy))
            }
        }
    }
    if (state.askNotice) {
        InfoDialog(
            title = stringResource(R.string.plan_notice_title),
            body = stringResource(R.string.plan_notice_body),
            confirm = stringResource(R.string.plan_notice_accept),
            onConfirm = actions.acceptNotice,
            onDismiss = actions.declineNotice,
        )
    }
}

@Composable
private fun ProblemBanner(problem: PlanProblem, question: String?, onRetry: () -> Unit) {
    val text = when (problem) {
        PlanProblem.OFFLINE -> stringResource(R.string.plan_offline)
        PlanProblem.UNAVAILABLE -> stringResource(R.string.plan_unavailable)
        PlanProblem.DAILY_LIMIT -> stringResource(R.string.plan_daily_limit)
        PlanProblem.GOAL_TOO_VAGUE -> question ?: stringResource(R.string.plan_too_vague)
        PlanProblem.GOAL_REFUSED -> stringResource(R.string.plan_refused)
    }
    val canRetry = problem == PlanProblem.OFFLINE || problem == PlanProblem.UNAVAILABLE
    Banner(
        text = text,
        tone = if (problem == PlanProblem.GOAL_TOO_VAGUE) BannerTone.Info else BannerTone.Warning,
        action = if (canRetry) stringResource(R.string.action_try_again) else null,
        onAction = onRetry,
    )
}

@Composable
private fun ReviewStep(state: PlanState, plan: Plan, actions: PlanActions) {
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var editTodo by rememberSaveable { mutableStateOf<Int?>(null) }
    var editHabit by rememberSaveable { mutableStateOf<Int?>(null) }
    val today = state.now.toLocalDate()
    BackHandler { askDiscard = true }
    PlanScaffold(
        title = stringResource(R.string.plan_review_title),
        onClose = { askDiscard = true },
        bar = {
            ActionBar {
                val problem = when {
                    state.saveFailed -> R.string.error_generic
                    state.hasErrors -> R.string.plan_fix_first
                    else -> null
                }
                if (problem != null) FieldError(stringResource(problem), Modifier.padding(bottom = Spacing.x8))
                PrimaryButton(
                    text = if (plan.keptCount == 0) stringResource(R.string.plan_add_none)
                    else pluralStringResource(R.plurals.plan_add, plan.keptCount, plan.keptCount),
                    onClick = actions.add,
                    enabled = state.canAdd,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, top = Spacing.x8, bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            if (state.undone) item(key = "undone") { Banner(stringResource(R.string.plan_undone), BannerTone.Info) }
            item(key = "intro") { SupportText(stringResource(R.string.plan_review_body)) }
            if (plan.assumptions.isNotEmpty()) {
                item(key = "assumptions") {
                    Banner(stringResource(R.string.plan_assumed, plan.assumptions.joinToString(" ")), BannerTone.Info)
                }
            }
            if (plan.todos.isNotEmpty()) {
                item(key = "category") {
                    TodoTextField(
                        value = plan.categoryName,
                        onValueChange = actions.category,
                        label = stringResource(R.string.plan_category),
                        maxLength = Category.MAX_NAME_LENGTH,
                        modifier = Modifier.padding(top = Spacing.x8),
                    )
                }
                item(key = "todos") {
                    SectionHeader(
                        stringResource(R.string.nav_todos),
                        trailing = stringResource(R.string.plan_kept, plan.keptTodos.size, plan.todos.size),
                    )
                }
                itemsIndexed(plan.todos, key = { index, _ -> "todo-$index" }) { index, todo ->
                    TodoItem(
                        todo = todo,
                        error = if (todo.kept) state.errorOf(todo)?.let { stringResource(it.message) } else null,
                        today = today,
                        onKeep = { actions.todo(index, todo.copy(kept = it)) },
                        onEdit = { editTodo = index },
                    )
                }
            }
            if (plan.habits.isNotEmpty()) {
                item(key = "habits") {
                    SectionHeader(
                        stringResource(R.string.nav_habits),
                        trailing = stringResource(R.string.plan_kept, plan.keptHabits.size, plan.habits.size),
                    )
                }
                itemsIndexed(plan.habits, key = { index, _ -> "habit-$index" }) { index, habit ->
                    HabitItem(
                        habit = habit,
                        error = if (habit.kept) state.errorOf(habit)?.let { stringResource(it.message) } else null,
                        onKeep = { actions.habit(index, habit.copy(kept = it)) },
                        onEdit = { editHabit = index },
                    )
                }
            }
        }
    }
    // An edited item is one the user wants, so saving it ticks it.
    editTodo?.let { index ->
        PlannedTodoSheet(
            todo = plan.todos[index],
            now = state.now,
            onSave = { actions.todo(index, it.copy(kept = true)); editTodo = null },
            onDismiss = { editTodo = null },
        )
    }
    editHabit?.let { index ->
        PlannedHabitSheet(
            habit = plan.habits[index],
            today = today,
            weekStart = state.weekStart,
            onSave = { actions.habit(index, it.copy(kept = true)); editHabit = null },
            onDismiss = { editHabit = null },
        )
    }
    if (askDiscard) {
        DangerDialog(
            title = stringResource(R.string.plan_discard_title),
            body = stringResource(R.string.plan_discard_body),
            confirm = stringResource(R.string.discard_confirm),
            onConfirm = { askDiscard = false; actions.discard() },
            onDismiss = { askDiscard = false },
        )
    }
}

@Composable
private fun TodoItem(todo: PlannedTodo, error: String?, today: LocalDate, onKeep: (Boolean) -> Unit, onEdit: () -> Unit) {
    PlanItem(todo.title, todo.description, todo.kept, error, onKeep, onEdit) {
        if (todo.dueDate != null) {
            DeadlineTag(
                formatDue(todo.dueDate, todo.dueTime, today),
                if (todo.dueDate == today) DeadlineTone.Today else DeadlineTone.Later,
            )
        }
        // As on the todo rows: medium is the usual one and shows nothing.
        if (todo.priority != TodoPriority.MEDIUM) PriorityTag(todo.priority)
    }
}

@Composable
private fun HabitItem(habit: PlannedHabit, error: String?, onKeep: (Boolean) -> Unit, onEdit: () -> Unit) {
    PlanItem(
        title = habit.name,
        description = habit.description,
        kept = habit.kept,
        error = error,
        onKeep = onKeep,
        onEdit = onEdit,
        trailing = { IconTile(HabitIcon.fromKey(habit.icon), StickerColor.fromHex(habit.color)) },
    ) {
        val times = habit.targetCount
        val schedule = listOfNotNull(
            daysText(habit.daysMask),
            if (times > 1) pluralStringResource(R.plurals.schedule_n_a_day, times, times) else null,
        )
        Text(
            schedule.joinToString(" · "),
            style = TodoTheme.type.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One suggestion: the box says whether it will be added, a tap on the rest edits it. The box is the plain
 * one of the dialogs, not the todo checkbox, which means "done".
 */
@Composable
private fun PlanItem(
    title: String,
    description: String,
    kept: Boolean,
    error: String?,
    onKeep: (Boolean) -> Unit,
    onEdit: () -> Unit,
    trailing: @Composable () -> Unit = {},
    tags: @Composable () -> Unit,
) {
    val spoken = stringResource(R.string.plan_keep_spoken, title)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(TodoTheme.shapes.page)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClickLabel = stringResource(R.string.action_edit), role = Role.Button, onClick = onEdit)
            .padding(start = Spacing.x4, end = Spacing.x12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(Spacing.minTouchTarget)
                .toggleable(kept, role = Role.Checkbox, onValueChange = onKeep)
                .semantics { contentDescription = spoken },
            contentAlignment = Alignment.Center,
        ) {
            Checkbox(checked = kept, onCheckedChange = null)
        }
        Column(
            Modifier.weight(1f).padding(vertical = Spacing.x12),
            verticalArrangement = Arrangement.spacedBy(Spacing.x4),
        ) {
            Text(
                title,
                style = TodoTheme.type.bodyLarge,
                color = if (kept) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (description.isNotBlank()) SupportText(description)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) { tags() }
            if (error != null) FieldError(error)
        }
        trailing()
    }
}

@Composable
private fun AddedStep(state: PlanState, added: AddedPlan, actions: PlanActions) {
    PlanScaffold(
        title = stringResource(R.string.plan_title),
        onClose = actions.close,
        bar = {
            ActionBar {
                if (state.saveFailed) FieldError(stringResource(R.string.error_generic), Modifier.padding(bottom = Spacing.x8))
                PrimaryButton(stringResource(R.string.action_done), actions.close, enabled = !state.saving)
                if (state.canUndo) {
                    TextActionButton(
                        stringResource(R.string.plan_undo),
                        onClick = actions.undo,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(top = Spacing.x8, bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            EmptyState(
                title = stringResource(R.string.plan_added_title),
                body = addedText(added),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (added.categoryId != null) {
                SecondaryButton(
                    stringResource(R.string.plan_open_category, added.categoryName),
                    onClick = { actions.openCategory(added.categoryId) },
                    enabled = !state.saving,
                )
            }
        }
    }
}

/** "8 todos in “Phu Quoc trip” and 2 habits." */
@Composable
private fun addedText(added: AddedPlan): String {
    val todos = added.todoIds.size
    val habits = added.habitIds.size
    val todoText = pluralStringResource(R.plurals.todos_count, todos, todos).let {
        if (added.categoryId == null) it else stringResource(R.string.plan_added_todos_in, it, added.categoryName)
    }
    val habitText = pluralStringResource(R.plurals.habits_count, habits, habits)
    return when {
        habits == 0 -> stringResource(R.string.plan_added_one, todoText)
        todos == 0 -> stringResource(R.string.plan_added_one, habitText)
        else -> stringResource(R.string.plan_added_both, todoText, habitText)
    }
}

@Composable
private fun SupportText(text: String) {
    Text(text, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val PLACEHOLDERS = 5
